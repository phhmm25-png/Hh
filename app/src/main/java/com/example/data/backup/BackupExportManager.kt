package com.example.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ParsedBackupPayload(
    val stationName: String,
    val exportedAtMillis: Long,
    val subscribers: List<SubscriberEntity>,
    val payments: List<PaymentEntity>,
    val schedules: List<SupplyRecordEntity>,
    val plans: List<SubscriptionPlanEntity> = emptyList(),
    val staff: List<StaffMemberEntity> = emptyList(),
    val stationOperations: List<StationOperationEntity> = emptyList(),
    val financeEntries: List<FinanceEntryEntity> = emptyList()
)

object BackupExportManager {
    private const val BACKUP_VERSION = 6

    fun buildTimestampedFilename(prefix: String, extension: String): String {
        val fmt = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
        return "${prefix}_${fmt.format(Date())}.$extension"
    }

    suspend fun serializeFullBackupJson(
        settings: StationSettings,
        subscribers: List<SubscriberEntity>,
        payments: List<PaymentEntity>,
        schedules: List<SupplyRecordEntity>,
        plans: List<SubscriptionPlanEntity>,
        staff: List<StaffMemberEntity>,
        stationOperations: List<StationOperationEntity> = emptyList(),
        financeEntries: List<FinanceEntryEntity> = emptyList()
    ): String = withContext(Dispatchers.Default) {
        val root = JSONObject().apply {
            put("app", "سوبرا - محطة سجاد آرو")
            put("schemaVersion", BACKUP_VERSION)
            put("exportedAtMillis", System.currentTimeMillis())
            put("settings", JSONObject().apply {
                put("stationName", settings.stationName)
                put("currencyLabel", settings.currencyLabel)
                put("defaultMonthlyFee", settings.defaultMonthlyFee)
                put("defaultCapacityLiters", settings.defaultCapacityLiters)
                put("defaultIsExternalTank", settings.defaultIsExternalTank)
                put("defaultIntervalDays", settings.defaultIntervalDays)
                put("defaultLandmark", settings.defaultLandmark)
                put("defaultAreaAddress", settings.defaultAreaAddress)
                put("defaultPlanId", settings.defaultPlanId)
            })
            put("plans", JSONArray().apply {
                plans.forEach { pl ->
                    put(JSONObject().apply {
                        put("id", pl.id)
                        put("name", pl.name)
                        put("capacityLiters", pl.capacityLiters)
                        put("isExternalTank", pl.isExternalTank)
                        put("tankTypeLabel", pl.tankTypeLabel)
                        put("price", pl.price)
                        put("supplyIntervalDays", pl.supplyIntervalDays)
                        put("description", pl.description)
                        put("active", pl.active)
                        put("createdAt", pl.createdAt)
                        put("updatedAt", pl.updatedAt)
                    })
                }
            })
            put("staff", JSONArray().apply {
                staff.forEach { st ->
                    put(JSONObject().apply {
                        put("id", st.id)
                        put("fullName", st.fullName)
                        put("phone", st.phone)
                        put("roleTitle", st.roleTitle)
                        put("pinCode", st.pinCode)
                        put("isManager", st.isManager)
                        put("active", st.active)
                        put("canManageSubscribers", st.canManageSubscribers)
                        put("canRecordPayments", st.canRecordPayments)
                        put("canExecuteSupply", st.canExecuteSupply)
                        put("canViewReportsBackup", st.canViewReportsBackup)
                        put("canDeleteRecords", st.canDeleteRecords)
                        put("canEditSettingsAndStaff", st.canEditSettingsAndStaff)
                        put("createdAt", st.createdAt)
                        put("updatedAt", st.updatedAt)
                    })
                }
            })
            put("subscribers", JSONArray().apply {
                subscribers.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("tankNumber", s.tankNumber)
                        put("fullName", s.fullName)
                        put("phone", s.phone)
                        put("zone", s.zone)
                        put("tankCapacityLiters", s.tankCapacityLiters)
                        put("isExternalTank", s.isExternalTank)
                        put("monthlyFee", s.monthlyFee)
                        put("currentBalanceDue", s.currentBalanceDue)
                        put("supplyIntervalDays", s.supplyIntervalDays)
                        if (s.lastSupplyEpochMillis != null) put("lastSupplyEpochMillis", s.lastSupplyEpochMillis)
                        if (s.nextSupplyEpochMillis != null) put("nextSupplyEpochMillis", s.nextSupplyEpochMillis)
                        put("active", s.active)
                        put("notes", s.notes)
                        put("photoPath", s.photoPath)
                        put("locationAddress", s.locationAddress)
                        if (s.latitude != null) put("latitude", s.latitude)
                        if (s.longitude != null) put("longitude", s.longitude)
                        if (s.planId != null) put("planId", s.planId)
                        put("planNameSnapshot", s.planNameSnapshot)
                        put("createdAt", s.createdAt)
                        put("updatedAt", s.updatedAt)
                    })
                }
            })
            put("payments", JSONArray().apply {
                payments.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("subscriberId", p.subscriberId)
                        put("tankNumberSnapshot", p.tankNumberSnapshot)
                        put("subscriberNameSnapshot", p.subscriberNameSnapshot)
                        put("amount", p.amount)
                        put("paymentDateEpochMillis", p.paymentDateEpochMillis)
                        put("paymentMethod", p.paymentMethod)
                        put("receiptNumber", p.receiptNumber)
                        put("notes", p.notes)
                        put("createdAt", p.createdAt)
                    })
                }
            })
            put("schedules", JSONArray().apply {
                schedules.forEach { r ->
                    put(JSONObject().apply {
                        put("id", r.id)
                        put("subscriberId", r.subscriberId)
                        put("tankNumberSnapshot", r.tankNumberSnapshot)
                        put("subscriberNameSnapshot", r.subscriberNameSnapshot)
                        put("zoneSnapshot", r.zoneSnapshot)
                        put("scheduledDateEpochMillis", r.scheduledDateEpochMillis)
                        if (r.completedDateEpochMillis != null) put("completedDateEpochMillis", r.completedDateEpochMillis)
                        put("status", r.status)
                        put("quantityLiters", r.quantityLiters)
                        put("chargeAmount", r.chargeAmount)
                        put("driverOrOperator", r.driverOrOperator)
                        put("notes", r.notes)
                        put("createdAt", r.createdAt)
                    })
                }
            })
            put("stationOperations", JSONArray().apply {
                stationOperations.forEach { op ->
                    put(JSONObject().apply {
                        put("id", op.id)
                        put("operationType", op.operationType)
                        put("recordedAtMillis", op.recordedAtMillis)
                        if (op.reminderIntervalDays != null) put("reminderIntervalDays", op.reminderIntervalDays)
                        if (op.tdsPpm != null) put("tdsPpm", op.tdsPpm)
                        put("tdsQualityLabel", op.tdsQualityLabel)
                        put("maintenanceKind", op.maintenanceKind)
                        put("operatorName", op.operatorName)
                        put("notes", op.notes)
                        put("createdAt", op.createdAt)
                    })
                }
            })
            put("financeEntries", JSONArray().apply {
                financeEntries.forEach { fe ->
                    put(JSONObject().apply {
                        put("id", fe.id)
                        put("entryType", fe.entryType)
                        put("category", fe.category)
                        put("title", fe.title)
                        put("amount", fe.amount)
                        put("entryDateMillis", fe.entryDateMillis)
                        if (fe.subscriberId != null) put("subscriberId", fe.subscriberId)
                        put("subscriberNameSnapshot", fe.subscriberNameSnapshot)
                        put("debtDirection", fe.debtDirection)
                        put("isSettled", fe.isSettled)
                        if (fe.settledAtMillis != null) put("settledAtMillis", fe.settledAtMillis)
                        put("notes", fe.notes)
                        put("createdAt", fe.createdAt)
                        put("updatedAt", fe.updatedAt)
                    })
                }
            })
        }
        root.toString(2)
    }

    suspend fun parseFullBackupJson(rawJson: String): Result<ParsedBackupPayload> = withContext(Dispatchers.Default) {
        try {
            val root = JSONObject(rawJson)
            if (!root.has("subscribers")) {
                return@withContext Result.failure(IllegalArgumentException("الملف لا يحتوي على بيانات صالحة لتطبيق سوبرا"))
            }
            val settingsObj = root.optJSONObject("settings")
            val stationName = settingsObj?.optString("stationName", "محطة سجاد آرو") ?: "محطة سجاد آرو"
            val exportedAt = root.optLong("exportedAtMillis", System.currentTimeMillis())

            val plansArr = root.optJSONArray("plans") ?: JSONArray()
            val plans = ArrayList<SubscriptionPlanEntity>(plansArr.length())
            for (i in 0 until plansArr.length()) {
                val obj = plansArr.getJSONObject(i)
                plans.add(
                    SubscriptionPlanEntity(
                        id = obj.optLong("id", (i + 1).toLong()),
                        name = obj.optString("name", "باقة #${i + 1}"),
                        capacityLiters = obj.optInt("capacityLiters", 500),
                        isExternalTank = obj.optBoolean("isExternalTank", false),
                        tankTypeLabel = obj.optString("tankTypeLabel", ""),
                        price = obj.optDouble("price", 0.0),
                        supplyIntervalDays = obj.optInt("supplyIntervalDays", 7).coerceAtLeast(1),
                        description = obj.optString("description", ""),
                        active = obj.optBoolean("active", true),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }

            val staffArr = root.optJSONArray("staff") ?: JSONArray()
            val staff = ArrayList<StaffMemberEntity>(staffArr.length())
            for (i in 0 until staffArr.length()) {
                val obj = staffArr.getJSONObject(i)
                staff.add(
                    StaffMemberEntity(
                        id = obj.optLong("id", (i + 1).toLong()),
                        fullName = obj.optString("fullName", "موظف #${i + 1}"),
                        phone = obj.optString("phone", ""),
                        roleTitle = obj.optString("roleTitle", "موظف"),
                        pinCode = obj.optString("pinCode", ""),
                        isManager = obj.optBoolean("isManager", false),
                        active = obj.optBoolean("active", true),
                        canManageSubscribers = obj.optBoolean("canManageSubscribers", true),
                        canRecordPayments = obj.optBoolean("canRecordPayments", true),
                        canExecuteSupply = obj.optBoolean("canExecuteSupply", true),
                        canViewReportsBackup = obj.optBoolean("canViewReportsBackup", false),
                        canDeleteRecords = obj.optBoolean("canDeleteRecords", false),
                        canEditSettingsAndStaff = obj.optBoolean("canEditSettingsAndStaff", false),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }

            val subsArr = root.optJSONArray("subscribers") ?: JSONArray()
            val subscribers = ArrayList<SubscriberEntity>(subsArr.length())
            for (i in 0 until subsArr.length()) {
                val obj = subsArr.getJSONObject(i)
                subscribers.add(
                    SubscriberEntity(
                        id = obj.optLong("id", (i + 1).toLong()),
                        tankNumber = obj.optInt("tankNumber", i + 1),
                        fullName = obj.optString("fullName", "مشترك #${i + 1}"),
                        phone = obj.optString("phone", ""),
                        zone = obj.optString("zone", "").let { if (it == "القطاع الأول") "" else it },
                        tankCapacityLiters = obj.optInt("tankCapacityLiters", 500),
                        isExternalTank = obj.optBoolean("isExternalTank", false),
                        monthlyFee = obj.optDouble("monthlyFee", 0.0),
                        currentBalanceDue = obj.optDouble("currentBalanceDue", 0.0),
                        supplyIntervalDays = obj.optInt("supplyIntervalDays", 7).coerceAtLeast(1),
                        lastSupplyEpochMillis = if (obj.has("lastSupplyEpochMillis") && !obj.isNull("lastSupplyEpochMillis")) obj.optLong("lastSupplyEpochMillis") else null,
                        nextSupplyEpochMillis = if (obj.has("nextSupplyEpochMillis") && !obj.isNull("nextSupplyEpochMillis")) obj.optLong("nextSupplyEpochMillis") else null,
                        active = obj.optBoolean("active", true),
                        notes = obj.optString("notes", ""),
                        photoPath = obj.optString("photoPath", ""),
                        locationAddress = obj.optString("locationAddress", ""),
                        latitude = if (obj.has("latitude") && !obj.isNull("latitude")) obj.optDouble("latitude") else null,
                        longitude = if (obj.has("longitude") && !obj.isNull("longitude")) obj.optDouble("longitude") else null,
                        planId = if (obj.has("planId") && !obj.isNull("planId")) obj.optLong("planId") else null,
                        planNameSnapshot = obj.optString("planNameSnapshot", ""),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }

            val validSubscriberIds = subscribers.map { it.id }.toHashSet()
            val payArr = root.optJSONArray("payments") ?: JSONArray()
            val payments = ArrayList<PaymentEntity>(payArr.length())
            for (i in 0 until payArr.length()) {
                val obj = payArr.getJSONObject(i)
                val subId = obj.optLong("subscriberId", -1L)
                if (subId in validSubscriberIds) {
                    payments.add(
                        PaymentEntity(
                            id = obj.optLong("id", (i + 1).toLong()),
                            subscriberId = subId,
                            tankNumberSnapshot = obj.optInt("tankNumberSnapshot", 0),
                            subscriberNameSnapshot = obj.optString("subscriberNameSnapshot", ""),
                            amount = obj.optDouble("amount", 0.0),
                            paymentDateEpochMillis = obj.optLong("paymentDateEpochMillis", System.currentTimeMillis()),
                            paymentMethod = obj.optString("paymentMethod", "نقدي"),
                            receiptNumber = obj.optString("receiptNumber", ""),
                            notes = obj.optString("notes", ""),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            val schArr = root.optJSONArray("schedules") ?: JSONArray()
            val schedules = ArrayList<SupplyRecordEntity>(schArr.length())
            for (i in 0 until schArr.length()) {
                val obj = schArr.getJSONObject(i)
                val subId = obj.optLong("subscriberId", -1L)
                if (subId in validSubscriberIds) {
                    schedules.add(
                        SupplyRecordEntity(
                            id = obj.optLong("id", (i + 1).toLong()),
                            subscriberId = subId,
                            tankNumberSnapshot = obj.optInt("tankNumberSnapshot", 0),
                            subscriberNameSnapshot = obj.optString("subscriberNameSnapshot", ""),
                            zoneSnapshot = obj.optString("zoneSnapshot", "").let { if (it == "القطاع الأول") "" else it },
                            scheduledDateEpochMillis = obj.optLong("scheduledDateEpochMillis", System.currentTimeMillis()),
                            completedDateEpochMillis = if (obj.has("completedDateEpochMillis") && !obj.isNull("completedDateEpochMillis")) obj.optLong("completedDateEpochMillis") else null,
                            status = SupplyStatus.fromRaw(obj.optString("status")).name,
                            quantityLiters = obj.optInt("quantityLiters", 500),
                            chargeAmount = obj.optDouble("chargeAmount", 0.0),
                            driverOrOperator = obj.optString("driverOrOperator", ""),
                            notes = obj.optString("notes", ""),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            val opsArr = root.optJSONArray("stationOperations") ?: JSONArray()
            val stationOperations = ArrayList<StationOperationEntity>(opsArr.length())
            for (i in 0 until opsArr.length()) {
                val obj = opsArr.getJSONObject(i)
                stationOperations.add(
                    StationOperationEntity(
                        id = obj.optLong("id", (i + 1).toLong()),
                        operationType = StationOperationType.fromRaw(obj.optString("operationType")).name,
                        recordedAtMillis = obj.optLong("recordedAtMillis", System.currentTimeMillis()),
                        reminderIntervalDays = if (obj.has("reminderIntervalDays") && !obj.isNull("reminderIntervalDays")) obj.optInt("reminderIntervalDays") else null,
                        tdsPpm = if (obj.has("tdsPpm") && !obj.isNull("tdsPpm")) obj.optDouble("tdsPpm") else null,
                        tdsQualityLabel = obj.optString("tdsQualityLabel", ""),
                        maintenanceKind = obj.optString("maintenanceKind", ""),
                        operatorName = obj.optString("operatorName", ""),
                        notes = obj.optString("notes", ""),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            val finArr = root.optJSONArray("financeEntries") ?: JSONArray()
            val financeEntries = ArrayList<FinanceEntryEntity>(finArr.length())
            for (i in 0 until finArr.length()) {
                val obj = finArr.getJSONObject(i)
                financeEntries.add(
                    FinanceEntryEntity(
                        id = obj.optLong("id", (i + 1).toLong()),
                        entryType = FinanceEntryType.fromRaw(obj.optString("entryType")).name,
                        category = obj.optString("category", ""),
                        title = obj.optString("title", "قيد مالي #${i + 1}"),
                        amount = obj.optDouble("amount", 0.0),
                        entryDateMillis = obj.optLong("entryDateMillis", System.currentTimeMillis()),
                        subscriberId = if (obj.has("subscriberId") && !obj.isNull("subscriberId")) obj.optLong("subscriberId") else null,
                        subscriberNameSnapshot = obj.optString("subscriberNameSnapshot", ""),
                        debtDirection = DebtDirection.fromRaw(obj.optString("debtDirection")).name,
                        isSettled = obj.optBoolean("isSettled", false),
                        settledAtMillis = if (obj.has("settledAtMillis") && !obj.isNull("settledAtMillis")) obj.optLong("settledAtMillis") else null,
                        notes = obj.optString("notes", ""),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }

            Result.success(
                ParsedBackupPayload(
                    stationName = stationName,
                    exportedAtMillis = exportedAt,
                    subscribers = subscribers,
                    payments = payments,
                    schedules = schedules,
                    plans = plans,
                    staff = staff,
                    stationOperations = stationOperations,
                    financeEntries = financeEntries
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildSubscribersCsv(subscribers: List<SubscriberEntity>, currency: String): String {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val sb = StringBuilder("\uFEFF")
        sb.appendLine("رقم الخزان,اسم المشترك,أرقام الهاتف,أقرب نقطة دالة,الباقة,السعة (لتر),نوع الخزان,الاشتراك الشهري ($currency),المستحق الحالي ($currency),فترة التجهيز (أيام),العنوان,إحداثيات GPS,آخر تجهيز,التجهيز القادم,الحالة,ملاحظات")
        subscribers.forEach { s ->
            val lastStr = s.lastSupplyEpochMillis?.let { dateFmt.format(Date(it)) } ?: "لم يُجهز"
            val nextStr = s.nextSupplyEpochMillis?.let { dateFmt.format(Date(it)) } ?: "غير مجدول"
            val statusStr = if (s.active) "نشط" else "متوقف"
            val tankTypeStr = if (s.isExternalTank) "خزان خارجي" else "عادي"
            val gpsStr = if (s.latitude != null && s.longitude != null) "${s.latitude},${s.longitude}" else ""
            sb.appendLine(
                listOf(
                    s.tankNumber.toString(),
                    escapeCsv(s.fullName),
                    escapeCsv(s.phone),
                    escapeCsv(s.zone),
                    escapeCsv(s.planNameSnapshot),
                    s.tankCapacityLiters.toString(),
                    escapeCsv(tankTypeStr),
                    s.monthlyFee.toString(),
                    s.currentBalanceDue.toString(),
                    s.supplyIntervalDays.toString(),
                    escapeCsv(s.locationAddress),
                    escapeCsv(gpsStr),
                    escapeCsv(lastStr),
                    escapeCsv(nextStr),
                    escapeCsv(statusStr),
                    escapeCsv(s.notes)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun buildPaymentsCsv(payments: List<PaymentEntity>, currency: String): String {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val sb = StringBuilder("\uFEFF")
        sb.appendLine("رقم الدفعة,رقم الخزان,اسم المشترك,المبلغ ($currency),التاريخ والوقت,طريقة الدفع,رقم الوصل,ملاحظات")
        payments.forEach { p ->
            sb.appendLine(
                listOf(
                    p.id.toString(),
                    p.tankNumberSnapshot.toString(),
                    escapeCsv(p.subscriberNameSnapshot),
                    p.amount.toString(),
                    escapeCsv(dateFmt.format(Date(p.paymentDateEpochMillis))),
                    escapeCsv(p.paymentMethod),
                    escapeCsv(p.receiptNumber),
                    escapeCsv(p.notes)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun buildSchedulesCsv(records: List<SupplyRecordEntity>, currency: String): String {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val sb = StringBuilder("\uFEFF")
        sb.appendLine("رقم السجل,رقم الخزان,اسم المشترك,أقرب نقطة دالة,التاريخ المجدول,تاريخ التنفيذ,الحالة,الكمية (لتر),كلفة إضافية ($currency),المجهز,ملاحظات")
        records.forEach { r ->
            val schedStr = dateFmt.format(Date(r.scheduledDateEpochMillis))
            val compStr = r.completedDateEpochMillis?.let { dateFmt.format(Date(it)) } ?: "-"
            val statusLabel = SupplyStatus.fromRaw(r.status).arabicLabel
            sb.appendLine(
                listOf(
                    r.id.toString(),
                    r.tankNumberSnapshot.toString(),
                    escapeCsv(r.subscriberNameSnapshot),
                    escapeCsv(r.zoneSnapshot),
                    escapeCsv(schedStr),
                    escapeCsv(compStr),
                    escapeCsv(statusLabel),
                    r.quantityLiters.toString(),
                    r.chargeAmount.toString(),
                    escapeCsv(r.driverOrOperator),
                    escapeCsv(r.notes)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun buildStationOperationsCsv(operations: List<StationOperationEntity>): String {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val sb = StringBuilder("\uFEFF")
        sb.appendLine("رقم العملية,نوع العملية,التاريخ والوقت,فترة التنبيه (أيام),قراءة TDS (ppm),تقييم الجودة,نوع الصيانة,المشغل,ملاحظات")
        operations.forEach { op ->
            sb.appendLine(
                listOf(
                    op.id.toString(),
                    escapeCsv(StationOperationType.fromRaw(op.operationType).arabicLabel),
                    escapeCsv(dateFmt.format(Date(op.recordedAtMillis))),
                    op.reminderIntervalDays?.toString() ?: "-",
                    op.tdsPpm?.toString() ?: "-",
                    escapeCsv(op.tdsQualityLabel.ifBlank { "-" }),
                    escapeCsv(op.maintenanceKind.ifBlank { "-" }),
                    escapeCsv(op.operatorName),
                    escapeCsv(op.notes)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun buildFinanceCsv(entries: List<FinanceEntryEntity>, currency: String): String {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val sb = StringBuilder("\uFEFF")
        sb.appendLine("رقم السجل,القسم,التصنيف,العنوان / الاسم,المبلغ ($currency),التاريخ,اتجاه الدين,حالة التسديد,المشترك,ملاحظات")
        entries.forEach { e ->
            val typeLabel = FinanceEntryType.fromRaw(e.entryType).arabicLabel
            val dirLabel = if (e.entryType == FinanceEntryType.DEBT.name) DebtDirection.fromRaw(e.debtDirection).arabicLabel else "-"
            val settledLabel = if (e.entryType == FinanceEntryType.DEBT.name) (if (e.isSettled) "مسدّد" else "غير مسدّد") else "-"
            sb.appendLine(
                listOf(
                    e.id.toString(),
                    escapeCsv(typeLabel),
                    escapeCsv(e.category.ifBlank { "-" }),
                    escapeCsv(e.title),
                    e.amount.toString(),
                    escapeCsv(dateFmt.format(Date(e.entryDateMillis))),
                    escapeCsv(dirLabel),
                    escapeCsv(settledLabel),
                    escapeCsv(e.subscriberNameSnapshot.ifBlank { "-" }),
                    escapeCsv(e.notes)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        val cleaned = value.replace("\r", " ").replace("\n", " ")
        return if (cleaned.contains(",") || cleaned.contains("\"")) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else {
            cleaned
        }
    }

    suspend fun writeTextToUri(context: Context, uri: Uri, content: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(content.toByteArray(Charsets.UTF_8))
                    stream.flush()
                } ?: return@withContext Result.failure(IllegalStateException("تعذر فتح مسار الحفظ"))
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun readTextFromUri(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val content = context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.bufferedReader(Charsets.UTF_8).readText()
                } ?: return@withContext Result.failure(IllegalStateException("تعذر قراءة الملف المحدد"))
                Result.success(content)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun shareTextAsFile(
        context: Context,
        filename: String,
        mimeType: String,
        content: String,
        chooserTitle: String
    ): Result<Unit> {
        return try {
            val file = withContext(Dispatchers.IO) {
                val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                val target = File(exportDir, filename)
                target.writeText(content, Charsets.UTF_8)
                target
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, filename)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
