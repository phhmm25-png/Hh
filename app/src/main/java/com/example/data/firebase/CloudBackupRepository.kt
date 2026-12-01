package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.local.DebtDirection
import com.example.data.local.FinanceEntryEntity
import com.example.data.local.FinanceEntryType
import com.example.data.local.PaymentEntity
import com.example.data.local.StaffMemberEntity
import com.example.data.local.StationOperationEntity
import com.example.data.local.StationOperationType
import com.example.data.local.StationSettings
import com.example.data.local.SubscriberEntity
import com.example.data.local.SubscriptionPlanEntity
import com.example.data.local.SupplyRecordEntity
import com.example.data.local.SupplyStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class CloudSyncSummary(
    val stationName: String,
    val ownerEmail: String = "",
    val subscriberCount: Int = 0,
    val paymentCount: Int = 0,
    val scheduleCount: Int = 0,
    val planCount: Int = 0,
    val staffCount: Int = 0,
    val operationCount: Int = 0,
    val financeCount: Int = 0,
    val syncedAtMillis: Long = 0L
)

data class CloudRestoreData(
    val stationName: String,
    val ownerEmail: String = "",
    val settings: StationSettings? = null,
    val subscribers: List<SubscriberEntity>,
    val payments: List<PaymentEntity>,
    val schedules: List<SupplyRecordEntity>,
    val plans: List<SubscriptionPlanEntity> = emptyList(),
    val staff: List<StaffMemberEntity> = emptyList(),
    val stationOperations: List<StationOperationEntity> = emptyList(),
    val financeEntries: List<FinanceEntryEntity> = emptyList(),
    val syncedAtMillis: Long = 0L
)

class CloudBackupRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب Google أولاً للمزامنة عبر الإيميل.")
    }

    suspend fun uploadLocalSnapshotToCloud(
        settings: StationSettings,
        subscribers: List<SubscriberEntity>,
        payments: List<PaymentEntity>,
        schedules: List<SupplyRecordEntity>,
        plans: List<SubscriptionPlanEntity>,
        staff: List<StaffMemberEntity>,
        stationOperations: List<StationOperationEntity>,
        financeEntries: List<FinanceEntryEntity> = emptyList()
    ): Result<CloudSyncSummary> {
        var currentPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ownerEmail = (auth.currentUser?.email ?: settings.lastSyncedEmail).trim().take(200)
            val userDoc = db.collection("users").document(uid)
            val syncedNowMillis = System.currentTimeMillis()

            // 1. Sync subscribers
            currentPath = "users/$uid/subscribers"
            val subsCollection = userDoc.collection("subscribers")
            val existingSubIds = subsCollection.get().await().documents.map { it.id }.toHashSet()
            val validSubscribers = subscribers.filter { it.id >= 1L }
            val desiredSubIds = validSubscribers.map { "sub_${it.id}" }.toHashSet()

            validSubscribers.chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { s ->
                    val docId = "sub_${s.id}"
                    val docRef = subsCollection.document(docId)
                    val baseMap = mutableMapOf<String, Any>(
                        "tankNumber" to s.tankNumber.coerceIn(1, 100000),
                        "fullName" to s.fullName.take(150).ifBlank { "مشترك #${s.tankNumber}" },
                        "phone" to s.phone.take(300),
                        "zone" to s.zone.take(150),
                        "tankCapacityLiters" to s.tankCapacityLiters.coerceIn(0, 1000000),
                        "externalTank" to s.isExternalTank,
                        "monthlyFee" to s.monthlyFee.coerceAtLeast(0.0),
                        "currentBalanceDue" to s.currentBalanceDue,
                        "supplyIntervalDays" to s.supplyIntervalDays.coerceIn(1, 365),
                        "active" to s.active,
                        "notes" to s.notes.take(1000),
                        "locationAddress" to s.locationAddress.take(300),
                        "planNameSnapshot" to s.planNameSnapshot.take(150),
                        "localCreatedAtMillis" to s.createdAt.coerceAtLeast(0L),
                        "localUpdatedAtMillis" to s.updatedAt.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    s.lastSupplyEpochMillis?.takeIf { it >= 0L }?.let {
                        baseMap["lastSupplyEpochMillis"] = it
                    }
                    s.nextSupplyEpochMillis?.takeIf { it >= 0L }?.let {
                        baseMap["nextSupplyEpochMillis"] = it
                    }
                    s.latitude?.let { baseMap["latitude"] = it }
                    s.longitude?.let { baseMap["longitude"] = it }
                    s.planId?.takeIf { it >= 1L }?.let { baseMap["planLocalId"] = it }

                    if (docId in existingSubIds) {
                        batch.update(docRef, baseMap)
                    } else {
                        baseMap["userId"] = uid
                        baseMap["localId"] = s.id
                        baseMap["createdAt"] = FieldValue.serverTimestamp()
                        batch.set(docRef, baseMap)
                    }
                }
                batch.commit().await()
            }

            (existingSubIds - desiredSubIds).chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id -> batch.delete(subsCollection.document(id)) }
                batch.commit().await()
            }

            // 2. Sync payments
            currentPath = "users/$uid/payments"
            val payCollection = userDoc.collection("payments")
            val existingPayIds = payCollection.get().await().documents.map { it.id }.toHashSet()
            val validPayments = payments.filter { it.id >= 1L && it.subscriberId >= 1L && it.amount > 0.0 }
            val desiredPayIds = validPayments.map { "pay_${it.id}" }.toHashSet()

            validPayments.chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { p ->
                    val docId = "pay_${p.id}"
                    val docRef = payCollection.document(docId)
                    val baseMap = mutableMapOf<String, Any>(
                        "subscriberLocalId" to p.subscriberId,
                        "tankNumber" to p.tankNumberSnapshot.coerceIn(1, 100000),
                        "subscriberName" to p.subscriberNameSnapshot.take(150).ifBlank { "مشترك" },
                        "amount" to p.amount,
                        "paymentDateEpochMillis" to p.paymentDateEpochMillis.coerceAtLeast(0L),
                        "paymentMethod" to p.paymentMethod.take(40).ifBlank { "نقدي" },
                        "receiptNumber" to p.receiptNumber.take(40),
                        "notes" to p.notes.take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (docId in existingPayIds) {
                        batch.update(docRef, baseMap)
                    } else {
                        baseMap["userId"] = uid
                        baseMap["localId"] = p.id
                        baseMap["createdAt"] = FieldValue.serverTimestamp()
                        batch.set(docRef, baseMap)
                    }
                }
                batch.commit().await()
            }

            (existingPayIds - desiredPayIds).chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id -> batch.delete(payCollection.document(id)) }
                batch.commit().await()
            }

            // 3. Sync schedules (subscriber history / Tarsa logs)
            currentPath = "users/$uid/schedules"
            val schCollection = userDoc.collection("schedules")
            val existingSchIds = schCollection.get().await().documents.map { it.id }.toHashSet()
            val validSchedules = schedules.filter { it.id >= 1L && it.subscriberId >= 1L }
            val desiredSchIds = validSchedules.map { "sch_${it.id}" }.toHashSet()

            validSchedules.chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { r ->
                    val docId = "sch_${r.id}"
                    val docRef = schCollection.document(docId)
                    val baseMap = mutableMapOf<String, Any>(
                        "subscriberLocalId" to r.subscriberId,
                        "tankNumber" to r.tankNumberSnapshot.coerceIn(1, 100000),
                        "subscriberName" to r.subscriberNameSnapshot.take(150).ifBlank { "مشترك" },
                        "zoneSnapshot" to r.zoneSnapshot.take(150),
                        "scheduledDateEpochMillis" to r.scheduledDateEpochMillis.coerceAtLeast(0L),
                        "status" to SupplyStatus.fromRaw(r.status).name,
                        "quantityLiters" to r.quantityLiters.coerceIn(0, 1000000),
                        "chargeAmount" to r.chargeAmount.coerceAtLeast(0.0),
                        "driverOrOperator" to r.driverOrOperator.take(120),
                        "notes" to r.notes.take(500),
                        "localCreatedAtMillis" to r.createdAt.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    r.completedDateEpochMillis?.takeIf { it >= 0L }?.let {
                        baseMap["completedDateEpochMillis"] = it
                    }
                    if (docId in existingSchIds) {
                        batch.update(docRef, baseMap)
                    } else {
                        baseMap["userId"] = uid
                        baseMap["localId"] = r.id
                        baseMap["createdAt"] = FieldValue.serverTimestamp()
                        batch.set(docRef, baseMap)
                    }
                }
                batch.commit().await()
            }

            (existingSchIds - desiredSchIds).chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id -> batch.delete(schCollection.document(id)) }
                batch.commit().await()
            }

            // 4. Sync subscription plans & tank types
            currentPath = "users/$uid/plans"
            val plansCollection = userDoc.collection("plans")
            val existingPlanIds = plansCollection.get().await().documents.map { it.id }.toHashSet()
            val validPlans = plans.filter { it.id >= 1L }
            val desiredPlanIds = validPlans.map { "plan_${it.id}" }.toHashSet()

            validPlans.chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { p ->
                    val docId = "plan_${p.id}"
                    val docRef = plansCollection.document(docId)
                    val baseMap = mutableMapOf<String, Any>(
                        "name" to p.name.take(150).ifBlank { "باقة ${p.capacityLiters} لتر" },
                        "capacityLiters" to p.capacityLiters.coerceIn(1, 1000000),
                        "externalTank" to p.isExternalTank,
                        "tankTypeLabel" to p.tankTypeLabel.take(100),
                        "price" to p.price.coerceAtLeast(0.0),
                        "supplyIntervalDays" to p.supplyIntervalDays.coerceIn(1, 3650),
                        "description" to p.description.take(500),
                        "active" to p.active,
                        "localCreatedAtMillis" to p.createdAt.coerceAtLeast(0L),
                        "localUpdatedAtMillis" to p.updatedAt.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (docId in existingPlanIds) {
                        batch.update(docRef, baseMap)
                    } else {
                        baseMap["userId"] = uid
                        baseMap["localId"] = p.id
                        baseMap["createdAt"] = FieldValue.serverTimestamp()
                        batch.set(docRef, baseMap)
                    }
                }
                batch.commit().await()
            }

            (existingPlanIds - desiredPlanIds).chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id -> batch.delete(plansCollection.document(id)) }
                batch.commit().await()
            }

            // 5. Sync staff members
            currentPath = "users/$uid/staff"
            val staffCollection = userDoc.collection("staff")
            val existingStaffIds = staffCollection.get().await().documents.map { it.id }.toHashSet()
            val validStaff = staff.filter { it.id >= 1L }
            val desiredStaffIds = validStaff.map { "staff_${it.id}" }.toHashSet()

            validStaff.chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { m ->
                    val docId = "staff_${m.id}"
                    val docRef = staffCollection.document(docId)
                    val baseMap = mutableMapOf<String, Any>(
                        "fullName" to m.fullName.take(150).ifBlank { "موظف" },
                        "phone" to m.phone.take(120),
                        "roleTitle" to m.roleTitle.take(100),
                        "pinCode" to m.pinCode.take(20),
                        "manager" to m.isManager,
                        "active" to m.active,
                        "canManageSubscribers" to m.canManageSubscribers,
                        "canRecordPayments" to m.canRecordPayments,
                        "canExecuteSupply" to m.canExecuteSupply,
                        "canViewReportsBackup" to m.canViewReportsBackup,
                        "canDeleteRecords" to m.canDeleteRecords,
                        "canEditSettingsAndStaff" to m.canEditSettingsAndStaff,
                        "localCreatedAtMillis" to m.createdAt.coerceAtLeast(0L),
                        "localUpdatedAtMillis" to m.updatedAt.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (docId in existingStaffIds) {
                        batch.update(docRef, baseMap)
                    } else {
                        baseMap["userId"] = uid
                        baseMap["localId"] = m.id
                        baseMap["createdAt"] = FieldValue.serverTimestamp()
                        batch.set(docRef, baseMap)
                    }
                }
                batch.commit().await()
            }

            (existingStaffIds - desiredStaffIds).chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id -> batch.delete(staffCollection.document(id)) }
                batch.commit().await()
            }

            // 6. Sync station operations (TDS checks, filter changes, chemical wash, maintenance)
            currentPath = "users/$uid/station_operations"
            val opsCollection = userDoc.collection("station_operations")
            val existingOpIds = opsCollection.get().await().documents.map { it.id }.toHashSet()
            val validOps = stationOperations.filter { it.id >= 1L }
            val desiredOpIds = validOps.map { "op_${it.id}" }.toHashSet()

            validOps.chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { o ->
                    val docId = "op_${o.id}"
                    val docRef = opsCollection.document(docId)
                    val baseMap = mutableMapOf<String, Any>(
                        "operationType" to StationOperationType.fromRaw(o.operationType).name,
                        "recordedAtMillis" to o.recordedAtMillis.coerceAtLeast(0L),
                        "tdsQualityLabel" to o.tdsQualityLabel.take(100),
                        "maintenanceKind" to o.maintenanceKind.take(100),
                        "operatorName" to o.operatorName.take(120),
                        "notes" to o.notes.take(1000),
                        "localCreatedAtMillis" to o.createdAt.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    o.reminderIntervalDays?.takeIf { it in 1..3650 }?.let {
                        baseMap["reminderIntervalDays"] = it
                    }
                    o.tdsPpm?.takeIf { it >= 0.0 }?.let {
                        baseMap["tdsPpm"] = it
                    }
                    if (docId in existingOpIds) {
                        batch.update(docRef, baseMap)
                    } else {
                        baseMap["userId"] = uid
                        baseMap["localId"] = o.id
                        baseMap["createdAt"] = FieldValue.serverTimestamp()
                        batch.set(docRef, baseMap)
                    }
                }
                batch.commit().await()
            }

            (existingOpIds - desiredOpIds).chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id -> batch.delete(opsCollection.document(id)) }
                batch.commit().await()
            }

            // 7. Sync finance entries (revenues, expenses, debts)
            currentPath = "users/$uid/finance_entries"
            val finCollection = userDoc.collection("finance_entries")
            val existingFinIds = finCollection.get().await().documents.map { it.id }.toHashSet()
            val validFinance = financeEntries.filter { it.id >= 1L }
            val desiredFinIds = validFinance.map { "fin_${it.id}" }.toHashSet()

            validFinance.chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { fe ->
                    val docId = "fin_${fe.id}"
                    val docRef = finCollection.document(docId)
                    val baseMap = mutableMapOf<String, Any>(
                        "entryType" to FinanceEntryType.fromRaw(fe.entryType).name,
                        "category" to fe.category.take(100),
                        "title" to fe.title.take(200).ifBlank { "قيد مالي #${fe.id}" },
                        "amount" to fe.amount.coerceAtLeast(0.0),
                        "entryDateMillis" to fe.entryDateMillis.coerceAtLeast(0L),
                        "subscriberNameSnapshot" to fe.subscriberNameSnapshot.take(150),
                        "debtDirection" to DebtDirection.fromRaw(fe.debtDirection).name,
                        "settled" to fe.isSettled,
                        "notes" to fe.notes.take(1000),
                        "localCreatedAtMillis" to fe.createdAt.coerceAtLeast(0L),
                        "localUpdatedAtMillis" to fe.updatedAt.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    fe.subscriberId?.takeIf { it >= 1L }?.let {
                        baseMap["subscriberLocalId"] = it
                    }
                    fe.settledAtMillis?.takeIf { it >= 0L }?.let {
                        baseMap["settledAtMillis"] = it
                    }
                    if (docId in existingFinIds) {
                        batch.update(docRef, baseMap)
                    } else {
                        baseMap["userId"] = uid
                        baseMap["localId"] = fe.id
                        baseMap["createdAt"] = FieldValue.serverTimestamp()
                        batch.set(docRef, baseMap)
                    }
                }
                batch.commit().await()
            }

            (existingFinIds - desiredFinIds).chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id -> batch.delete(finCollection.document(id)) }
                batch.commit().await()
            }

            // 8. Write sync_meta/latest (including full StationSettings)
            currentPath = "users/$uid/sync_meta/latest"
            val metaRef = userDoc.collection("sync_meta").document("latest")
            val metaSnap = metaRef.get().await()
            val cleanStationName = settings.stationName.trim().take(150).ifBlank { "محطة سجاد آرو" }
            val metaMap = mutableMapOf<String, Any>(
                "ownerEmail" to ownerEmail,
                "stationName" to cleanStationName,
                "currencyLabel" to settings.currencyLabel.trim().take(30).ifBlank { "د.ع" },
                "defaultMonthlyFee" to settings.defaultMonthlyFee.coerceAtLeast(0.0),
                "defaultCapacityLiters" to settings.defaultCapacityLiters.coerceIn(1, 1000000),
                "defaultExternalTank" to settings.defaultIsExternalTank,
                "defaultIntervalDays" to settings.defaultIntervalDays.coerceIn(1, 3650),
                "defaultLandmark" to settings.defaultLandmark.trim().take(200),
                "defaultAreaAddress" to settings.defaultAreaAddress.trim().take(300),
                "defaultPlanId" to settings.defaultPlanId.coerceAtLeast(0L),
                "subscriberCount" to validSubscribers.size,
                "paymentCount" to validPayments.size,
                "scheduleCount" to validSchedules.size,
                "planCount" to validPlans.size,
                "staffCount" to validStaff.size,
                "operationCount" to validOps.size,
                "financeCount" to validFinance.size,
                "syncedAtMillis" to syncedNowMillis,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (metaSnap.exists()) {
                metaRef.update(metaMap).await()
            } else {
                metaMap["userId"] = uid
                metaMap["createdAt"] = FieldValue.serverTimestamp()
                metaRef.set(metaMap).await()
            }

            Result.success(
                CloudSyncSummary(
                    stationName = cleanStationName,
                    ownerEmail = ownerEmail,
                    subscriberCount = validSubscribers.size,
                    paymentCount = validPayments.size,
                    scheduleCount = validSchedules.size,
                    planCount = validPlans.size,
                    staffCount = validStaff.size,
                    operationCount = validOps.size,
                    financeCount = validFinance.size,
                    syncedAtMillis = syncedNowMillis
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun fetchCloudSnapshotMeta(): Result<CloudSyncSummary?> {
        val uid = auth.currentUser?.uid ?: return Result.success(null)
        val path = "users/$uid/sync_meta/latest"
        return try {
            val doc = db.collection("users").document(uid)
                .collection("sync_meta").document("latest")
                .get()
                .await()
            if (!doc.exists()) {
                Result.success(null)
            } else {
                val data = doc.data ?: emptyMap()
                Result.success(docToSummary(data))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun restoreFromCloudSnapshot(): Result<CloudRestoreData> {
        var currentPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userDoc = db.collection("users").document(uid)

            currentPath = "users/$uid/sync_meta/latest"
            val metaSnap = userDoc.collection("sync_meta").document("latest").get().await()
            val metaData = metaSnap.data ?: emptyMap()
            val summary = docToSummary(metaData)
            val restoredSettings = if (metaSnap.exists()) docToSettings(metaData) else null

            currentPath = "users/$uid/subscribers"
            val subSnap = userDoc.collection("subscribers").get().await()
            val subscribers = subSnap.documents.mapNotNull { doc -> docToSubscriber(doc) }

            currentPath = "users/$uid/payments"
            val paySnap = userDoc.collection("payments").get().await()
            val payments = paySnap.documents.mapNotNull { doc -> docToPayment(doc) }

            currentPath = "users/$uid/schedules"
            val schSnap = userDoc.collection("schedules").get().await()
            val schedules = schSnap.documents.mapNotNull { doc -> docToSchedule(doc, subscribers) }

            currentPath = "users/$uid/plans"
            val planSnap = userDoc.collection("plans").get().await()
            val plans = planSnap.documents.mapNotNull { doc -> docToPlan(doc) }

            currentPath = "users/$uid/staff"
            val staffSnap = userDoc.collection("staff").get().await()
            val staff = staffSnap.documents.mapNotNull { doc -> docToStaff(doc) }

            currentPath = "users/$uid/station_operations"
            val opsSnap = userDoc.collection("station_operations").get().await()
            val operations = opsSnap.documents.mapNotNull { doc -> docToStationOperation(doc) }

            currentPath = "users/$uid/finance_entries"
            val finSnap = userDoc.collection("finance_entries").get().await()
            val financeEntries = finSnap.documents.mapNotNull { doc -> docToFinanceEntry(doc) }

            Result.success(
                CloudRestoreData(
                    stationName = summary.stationName,
                    ownerEmail = summary.ownerEmail.ifBlank { auth.currentUser?.email ?: "" },
                    settings = restoredSettings,
                    subscribers = subscribers,
                    payments = payments,
                    schedules = schedules,
                    plans = plans,
                    staff = staff,
                    stationOperations = operations,
                    financeEntries = financeEntries,
                    syncedAtMillis = summary.syncedAtMillis
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, currentPath)
            Result.failure(e)
        }
    }

    private fun docToSummary(data: Map<String, Any>): CloudSyncSummary {
        return CloudSyncSummary(
            stationName = (data["stationName"] as? String)?.ifBlank { null } ?: "محطة سجاد آرو",
            ownerEmail = (data["ownerEmail"] as? String) ?: (auth.currentUser?.email ?: ""),
            subscriberCount = (data["subscriberCount"] as? Number)?.toInt() ?: 0,
            paymentCount = (data["paymentCount"] as? Number)?.toInt() ?: 0,
            scheduleCount = (data["scheduleCount"] as? Number)?.toInt() ?: 0,
            planCount = (data["planCount"] as? Number)?.toInt() ?: 0,
            staffCount = (data["staffCount"] as? Number)?.toInt() ?: 0,
            operationCount = (data["operationCount"] as? Number)?.toInt() ?: 0,
            financeCount = (data["financeCount"] as? Number)?.toInt() ?: 0,
            syncedAtMillis = (data["syncedAtMillis"] as? Number)?.toLong() ?: 0L
        )
    }

    private fun docToSettings(data: Map<String, Any>): StationSettings? {
        if (!data.containsKey("stationName")) return null
        return StationSettings(
            stationName = (data["stationName"] as? String)?.ifBlank { null } ?: "محطة سجاد آرو",
            currencyLabel = (data["currencyLabel"] as? String)?.ifBlank { null } ?: "د.ع",
            defaultMonthlyFee = (data["defaultMonthlyFee"] as? Number)?.toDouble() ?: 0.0,
            defaultCapacityLiters = (data["defaultCapacityLiters"] as? Number)?.toInt() ?: 500,
            defaultIsExternalTank = (data["defaultExternalTank"] as? Boolean) ?: false,
            defaultIntervalDays = ((data["defaultIntervalDays"] as? Number)?.toInt() ?: 30).coerceAtLeast(1),
            defaultLandmark = (data["defaultLandmark"] as? String) ?: "",
            defaultAreaAddress = (data["defaultAreaAddress"] as? String) ?: "",
            defaultPlanId = (data["defaultPlanId"] as? Number)?.toLong() ?: 0L,
            lastSyncedEmail = (data["ownerEmail"] as? String) ?: "",
            lastCloudSyncMillis = (data["syncedAtMillis"] as? Number)?.toLong() ?: 0L
        )
    }

    private fun docToSubscriber(doc: DocumentSnapshot): SubscriberEntity? {
        val data = doc.data ?: return null
        val localId = (data["localId"] as? Number)?.toLong() ?: return null
        val tankNumber = (data["tankNumber"] as? Number)?.toInt() ?: return null
        val now = System.currentTimeMillis()
        return SubscriberEntity(
            id = localId,
            tankNumber = tankNumber,
            fullName = (data["fullName"] as? String) ?: "مشترك #$tankNumber",
            phone = (data["phone"] as? String) ?: "",
            zone = (data["zone"] as? String) ?: "",
            tankCapacityLiters = (data["tankCapacityLiters"] as? Number)?.toInt() ?: 500,
            isExternalTank = (data["externalTank"] as? Boolean) ?: false,
            monthlyFee = (data["monthlyFee"] as? Number)?.toDouble() ?: 0.0,
            currentBalanceDue = (data["currentBalanceDue"] as? Number)?.toDouble() ?: 0.0,
            supplyIntervalDays = ((data["supplyIntervalDays"] as? Number)?.toInt() ?: 30).coerceAtLeast(1),
            lastSupplyEpochMillis = (data["lastSupplyEpochMillis"] as? Number)?.toLong(),
            nextSupplyEpochMillis = (data["nextSupplyEpochMillis"] as? Number)?.toLong(),
            active = (data["active"] as? Boolean) ?: true,
            notes = (data["notes"] as? String) ?: "",
            locationAddress = (data["locationAddress"] as? String) ?: "",
            latitude = (data["latitude"] as? Number)?.toDouble(),
            longitude = (data["longitude"] as? Number)?.toDouble(),
            planId = (data["planLocalId"] as? Number)?.toLong(),
            planNameSnapshot = (data["planNameSnapshot"] as? String) ?: "",
            createdAt = (data["localCreatedAtMillis"] as? Number)?.toLong() ?: now,
            updatedAt = (data["localUpdatedAtMillis"] as? Number)?.toLong() ?: now
        )
    }

    private fun docToPayment(doc: DocumentSnapshot): PaymentEntity? {
        val data = doc.data ?: return null
        val localId = (data["localId"] as? Number)?.toLong() ?: return null
        val subLocalId = (data["subscriberLocalId"] as? Number)?.toLong() ?: return null
        return PaymentEntity(
            id = localId,
            subscriberId = subLocalId,
            tankNumberSnapshot = (data["tankNumber"] as? Number)?.toInt() ?: 0,
            subscriberNameSnapshot = (data["subscriberName"] as? String) ?: "",
            amount = (data["amount"] as? Number)?.toDouble() ?: 0.0,
            paymentDateEpochMillis = (data["paymentDateEpochMillis"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            paymentMethod = (data["paymentMethod"] as? String) ?: "نقدي",
            receiptNumber = (data["receiptNumber"] as? String) ?: "",
            notes = (data["notes"] as? String) ?: ""
        )
    }

    private fun docToSchedule(
        doc: DocumentSnapshot,
        subscribers: List<SubscriberEntity>
    ): SupplyRecordEntity? {
        val data = doc.data ?: return null
        val localId = (data["localId"] as? Number)?.toLong() ?: return null
        val subLocalId = (data["subscriberLocalId"] as? Number)?.toLong() ?: return null
        val fallbackZone = subscribers.firstOrNull { it.id == subLocalId }?.zone ?: ""
        return SupplyRecordEntity(
            id = localId,
            subscriberId = subLocalId,
            tankNumberSnapshot = (data["tankNumber"] as? Number)?.toInt() ?: 0,
            subscriberNameSnapshot = (data["subscriberName"] as? String) ?: "",
            zoneSnapshot = (data["zoneSnapshot"] as? String) ?: fallbackZone,
            scheduledDateEpochMillis = (data["scheduledDateEpochMillis"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            completedDateEpochMillis = (data["completedDateEpochMillis"] as? Number)?.toLong(),
            status = SupplyStatus.fromRaw(data["status"] as? String).name,
            quantityLiters = (data["quantityLiters"] as? Number)?.toInt() ?: 500,
            chargeAmount = (data["chargeAmount"] as? Number)?.toDouble() ?: 0.0,
            driverOrOperator = (data["driverOrOperator"] as? String) ?: "",
            notes = (data["notes"] as? String) ?: "",
            createdAt = (data["localCreatedAtMillis"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    private fun docToPlan(doc: DocumentSnapshot): SubscriptionPlanEntity? {
        val data = doc.data ?: return null
        val localId = (data["localId"] as? Number)?.toLong() ?: return null
        val now = System.currentTimeMillis()
        return SubscriptionPlanEntity(
            id = localId,
            name = (data["name"] as? String) ?: "باقة",
            capacityLiters = (data["capacityLiters"] as? Number)?.toInt() ?: 500,
            isExternalTank = (data["externalTank"] as? Boolean) ?: false,
            tankTypeLabel = (data["tankTypeLabel"] as? String) ?: "",
            price = (data["price"] as? Number)?.toDouble() ?: 0.0,
            supplyIntervalDays = ((data["supplyIntervalDays"] as? Number)?.toInt() ?: 30).coerceAtLeast(1),
            description = (data["description"] as? String) ?: "",
            active = (data["active"] as? Boolean) ?: true,
            createdAt = (data["localCreatedAtMillis"] as? Number)?.toLong() ?: now,
            updatedAt = (data["localUpdatedAtMillis"] as? Number)?.toLong() ?: now
        )
    }

    private fun docToStaff(doc: DocumentSnapshot): StaffMemberEntity? {
        val data = doc.data ?: return null
        val localId = (data["localId"] as? Number)?.toLong() ?: return null
        val now = System.currentTimeMillis()
        return StaffMemberEntity(
            id = localId,
            fullName = (data["fullName"] as? String) ?: "موظف",
            phone = (data["phone"] as? String) ?: "",
            roleTitle = (data["roleTitle"] as? String) ?: "موظف",
            pinCode = (data["pinCode"] as? String) ?: "",
            isManager = (data["manager"] as? Boolean) ?: false,
            active = (data["active"] as? Boolean) ?: true,
            canManageSubscribers = (data["canManageSubscribers"] as? Boolean) ?: true,
            canRecordPayments = (data["canRecordPayments"] as? Boolean) ?: true,
            canExecuteSupply = (data["canExecuteSupply"] as? Boolean) ?: true,
            canViewReportsBackup = (data["canViewReportsBackup"] as? Boolean) ?: false,
            canDeleteRecords = (data["canDeleteRecords"] as? Boolean) ?: false,
            canEditSettingsAndStaff = (data["canEditSettingsAndStaff"] as? Boolean) ?: false,
            createdAt = (data["localCreatedAtMillis"] as? Number)?.toLong() ?: now,
            updatedAt = (data["localUpdatedAtMillis"] as? Number)?.toLong() ?: now
        )
    }

    private fun docToStationOperation(doc: DocumentSnapshot): StationOperationEntity? {
        val data = doc.data ?: return null
        val localId = (data["localId"] as? Number)?.toLong() ?: return null
        val now = System.currentTimeMillis()
        return StationOperationEntity(
            id = localId,
            operationType = StationOperationType.fromRaw(data["operationType"] as? String).name,
            recordedAtMillis = (data["recordedAtMillis"] as? Number)?.toLong() ?: now,
            reminderIntervalDays = (data["reminderIntervalDays"] as? Number)?.toInt(),
            tdsPpm = (data["tdsPpm"] as? Number)?.toDouble(),
            tdsQualityLabel = (data["tdsQualityLabel"] as? String) ?: "",
            maintenanceKind = (data["maintenanceKind"] as? String) ?: "",
            operatorName = (data["operatorName"] as? String) ?: "",
            notes = (data["notes"] as? String) ?: "",
            createdAt = (data["localCreatedAtMillis"] as? Number)?.toLong() ?: now
        )
    }

    private fun docToFinanceEntry(doc: DocumentSnapshot): FinanceEntryEntity? {
        val data = doc.data ?: return null
        val localId = (data["localId"] as? Number)?.toLong() ?: return null
        val now = System.currentTimeMillis()
        return FinanceEntryEntity(
            id = localId,
            entryType = FinanceEntryType.fromRaw(data["entryType"] as? String).name,
            category = (data["category"] as? String) ?: "",
            title = (data["title"] as? String) ?: "قيد مالي",
            amount = (data["amount"] as? Number)?.toDouble() ?: 0.0,
            entryDateMillis = (data["entryDateMillis"] as? Number)?.toLong() ?: now,
            subscriberId = (data["subscriberLocalId"] as? Number)?.toLong(),
            subscriberNameSnapshot = (data["subscriberNameSnapshot"] as? String) ?: "",
            debtDirection = DebtDirection.fromRaw(data["debtDirection"] as? String).name,
            isSettled = (data["settled"] as? Boolean) ?: false,
            settledAtMillis = (data["settledAtMillis"] as? Number)?.toLong(),
            notes = (data["notes"] as? String) ?: "",
            createdAt = (data["localCreatedAtMillis"] as? Number)?.toLong() ?: now,
            updatedAt = (data["localUpdatedAtMillis"] as? Number)?.toLong() ?: now
        )
    }
}
