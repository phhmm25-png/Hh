package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.backup.BackupExportManager
import com.example.data.backup.FinancePdfGenerator
import com.example.data.backup.MonthlyFinancePdfPayload
import com.example.data.backup.ParsedBackupPayload
import com.example.data.firebase.CloudBackupRepository
import com.example.data.firebase.CloudSyncSummary
import com.example.data.local.CachedGoogleSession
import com.example.data.local.DebtDirection
import com.example.data.local.FinanceEntryEntity
import com.example.data.local.FinanceEntryType
import com.example.data.local.PaymentEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.StaffMemberEntity
import com.example.data.local.StationOperationEntity
import com.example.data.local.StationOperationType
import com.example.data.local.StationSettings
import com.example.data.local.SubscriberEntity
import com.example.data.local.SubscriptionPlanEntity
import com.example.data.local.SupraDao
import com.example.data.local.SupraDatabase
import com.example.data.local.SupplyRecordEntity
import com.example.data.local.SupplyStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class SupraRepository(
    private val dao: SupraDao,
    private val settingsStore: SettingsDataStore,
    private val cloudBackupRepo: CloudBackupRepository
) {
    constructor(context: Context) : this(
        dao = SupraDatabase.getInstance(context.applicationContext).supraDao(),
        settingsStore = SettingsDataStore(context.applicationContext),
        cloudBackupRepo = CloudBackupRepository(context.applicationContext)
    )

    val allSubscribers: Flow<List<SubscriberEntity>> = dao.observeAllSubscribers()
    val allPayments: Flow<List<PaymentEntity>> = dao.observeAllPayments()
    val allSupplyRecords: Flow<List<SupplyRecordEntity>> = dao.observeAllSupplyRecords()
    val allPlans: Flow<List<SubscriptionPlanEntity>> = dao.observeAllPlans()
    val allStaff: Flow<List<StaffMemberEntity>> = dao.observeAllStaff()
    val allStationOperations: Flow<List<StationOperationEntity>> = dao.observeAllStationOperations()
    val allFinanceEntries: Flow<List<FinanceEntryEntity>> = dao.observeAllFinanceEntries()
    val stationSettings: Flow<StationSettings> = settingsStore.stationSettingsFlow
    val cachedGoogleSession: Flow<CachedGoogleSession> = settingsStore.cachedGoogleSessionFlow

    fun observePaymentsForSubscriber(subscriberId: Long): Flow<List<PaymentEntity>> =
        dao.observePaymentsForSubscriber(subscriberId)

    fun observeSupplyForSubscriber(subscriberId: Long): Flow<List<SupplyRecordEntity>> =
        dao.observeSupplyForSubscriber(subscriberId)

    suspend fun getNextSuggestedTankNumber(): Int = dao.getMaxTankNumber() + 1

    // --- Subscription Plans CRUD ---
    suspend fun savePlan(
        existingId: Long?,
        name: String,
        capacityLiters: Int,
        isExternalTank: Boolean,
        tankTypeLabel: String,
        price: Double,
        supplyIntervalDays: Int,
        description: String,
        active: Boolean,
        applyToLinkedSubscribers: Boolean
    ): Result<Unit> {
        return try {
            val cleanName = name.trim()
            if (cleanName.isBlank()) {
                return Result.failure(IllegalArgumentException("يرجى إدخال اسم الباقة"))
            }
            val cleanTypeLabel = tankTypeLabel.trim().ifBlank {
                if (isExternalTank) "خزان خارجي" else "خزان عادي"
            }
            val now = System.currentTimeMillis()
            if (existingId == null || existingId == 0L) {
                dao.insertPlan(
                    SubscriptionPlanEntity(
                        name = cleanName,
                        capacityLiters = capacityLiters.coerceAtLeast(50),
                        isExternalTank = isExternalTank,
                        tankTypeLabel = cleanTypeLabel,
                        price = price.coerceAtLeast(0.0),
                        supplyIntervalDays = supplyIntervalDays.coerceAtLeast(1),
                        description = description.trim(),
                        active = active,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            } else {
                val existing = dao.getPlanById(existingId)
                    ?: return Result.failure(IllegalStateException("الباقة غير موجودة"))
                val updated = existing.copy(
                    name = cleanName,
                    capacityLiters = capacityLiters.coerceAtLeast(50),
                    isExternalTank = isExternalTank,
                    tankTypeLabel = cleanTypeLabel,
                    price = price.coerceAtLeast(0.0),
                    supplyIntervalDays = supplyIntervalDays.coerceAtLeast(1),
                    description = description.trim(),
                    active = active,
                    updatedAt = now
                )
                dao.updatePlan(updated)
                val settings = settingsStore.stationSettingsFlow.first()
                if (settings.defaultPlanId == updated.id) {
                    settingsStore.setDefaultPlanSelection(
                        planId = updated.id,
                        capacityLiters = updated.capacityLiters,
                        isExternalTank = updated.isExternalTank,
                        price = updated.price,
                        intervalDays = updated.supplyIntervalDays
                    )
                }
                if (applyToLinkedSubscribers) {
                    dao.applyPlanChangesToLinkedSubscribers(
                        planId = updated.id,
                        planName = updated.name,
                        capacity = updated.capacityLiters,
                        isExternalTank = updated.isExternalTank,
                        price = updated.price,
                        intervalDays = updated.supplyIntervalDays,
                        updatedAt = now
                    )
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePlan(planId: Long): Result<Unit> {
        return try {
            dao.deletePlanSafely(planId)
            val settings = settingsStore.stationSettingsFlow.first()
            if (settings.defaultPlanId == planId) {
                settingsStore.setDefaultPlanSelection(planId = 0L)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Staff Members & Permissions CRUD ---
    suspend fun saveStaffMember(
        existingId: Long?,
        fullName: String,
        phone: String,
        roleTitle: String,
        pinCode: String,
        isManager: Boolean,
        active: Boolean,
        canManageSubscribers: Boolean,
        canRecordPayments: Boolean,
        canExecuteSupply: Boolean,
        canViewReportsBackup: Boolean,
        canDeleteRecords: Boolean,
        canEditSettingsAndStaff: Boolean
    ): Result<Unit> {
        return try {
            val cleanName = fullName.trim()
            if (cleanName.isBlank()) {
                return Result.failure(IllegalArgumentException("يرجى إدخال اسم الموظف"))
            }
            val now = System.currentTimeMillis()
            val entity = if (existingId == null || existingId == 0L) {
                StaffMemberEntity(
                    fullName = cleanName,
                    phone = phone.trim(),
                    roleTitle = roleTitle.trim().ifBlank { if (isManager) "مدير" else "موظف" },
                    pinCode = pinCode.trim(),
                    isManager = isManager,
                    active = active,
                    canManageSubscribers = if (isManager) true else canManageSubscribers,
                    canRecordPayments = if (isManager) true else canRecordPayments,
                    canExecuteSupply = if (isManager) true else canExecuteSupply,
                    canViewReportsBackup = if (isManager) true else canViewReportsBackup,
                    canDeleteRecords = if (isManager) true else canDeleteRecords,
                    canEditSettingsAndStaff = if (isManager) true else canEditSettingsAndStaff,
                    createdAt = now,
                    updatedAt = now
                )
            } else {
                val existing = dao.getStaffById(existingId)
                    ?: return Result.failure(IllegalStateException("ملف الموظف غير موجود"))
                existing.copy(
                    fullName = cleanName,
                    phone = phone.trim(),
                    roleTitle = roleTitle.trim().ifBlank { if (isManager) "مدير" else "موظف" },
                    pinCode = pinCode.trim(),
                    isManager = isManager,
                    active = active,
                    canManageSubscribers = if (isManager) true else canManageSubscribers,
                    canRecordPayments = if (isManager) true else canRecordPayments,
                    canExecuteSupply = if (isManager) true else canExecuteSupply,
                    canViewReportsBackup = if (isManager) true else canViewReportsBackup,
                    canDeleteRecords = if (isManager) true else canDeleteRecords,
                    canEditSettingsAndStaff = if (isManager) true else canEditSettingsAndStaff,
                    updatedAt = now
                )
            }
            if (existingId == null || existingId == 0L) {
                dao.insertStaff(entity)
            } else {
                dao.updateStaff(entity)
                val activeId = settingsStore.stationSettingsFlow.first().activeStaffId
                if (activeId == entity.id && !entity.active) {
                    settingsStore.setActiveStaffId(0L)
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleStaffActive(staff: StaffMemberEntity): Result<Unit> {
        return try {
            val updated = staff.copy(active = !staff.active, updatedAt = System.currentTimeMillis())
            dao.updateStaff(updated)
            val activeId = settingsStore.stationSettingsFlow.first().activeStaffId
            if (activeId == updated.id && !updated.active) {
                settingsStore.setActiveStaffId(0L)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteStaffMember(staffId: Long): Result<Unit> {
        return try {
            dao.deleteStaffById(staffId)
            val activeId = settingsStore.stationSettingsFlow.first().activeStaffId
            if (activeId == staffId) {
                settingsStore.setActiveStaffId(0L)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setActiveStaffId(staffId: Long) {
        settingsStore.setActiveStaffId(staffId)
    }

    // --- Station Maintenance, Filters, Chemical Wash & TDS ---
    suspend fun recordFilterChange(
        reminderIntervalDays: Int?,
        operatorName: String,
        notes: String
    ): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            dao.insertStationOperation(
                StationOperationEntity(
                    operationType = StationOperationType.FILTER_CHANGE.name,
                    recordedAtMillis = now,
                    reminderIntervalDays = reminderIntervalDays?.takeIf { it > 0 },
                    operatorName = operatorName.trim(),
                    notes = notes.trim(),
                    createdAt = now
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordChemicalWash(
        reminderIntervalDays: Int?,
        operatorName: String,
        notes: String
    ): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            dao.insertStationOperation(
                StationOperationEntity(
                    operationType = StationOperationType.CHEMICAL_WASH.name,
                    recordedAtMillis = now,
                    reminderIntervalDays = reminderIntervalDays?.takeIf { it > 0 },
                    operatorName = operatorName.trim(),
                    notes = notes.trim(),
                    createdAt = now
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordTdsCheck(
        tdsPpm: Double,
        qualityLabel: String,
        operatorName: String,
        notes: String
    ): Result<Unit> {
        return try {
            if (tdsPpm < 0.0) {
                return Result.failure(IllegalArgumentException("يرجى إدخال قراءة TDS صحيحة"))
            }
            val now = System.currentTimeMillis()
            dao.insertStationOperation(
                StationOperationEntity(
                    operationType = StationOperationType.TDS_CHECK.name,
                    recordedAtMillis = now,
                    tdsPpm = tdsPpm,
                    tdsQualityLabel = qualityLabel,
                    operatorName = operatorName.trim(),
                    notes = notes.trim(),
                    createdAt = now
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordStationMaintenance(
        maintenanceKind: String,
        operatorName: String,
        notes: String
    ): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            dao.insertStationOperation(
                StationOperationEntity(
                    operationType = StationOperationType.STATION_MAINTENANCE.name,
                    recordedAtMillis = now,
                    maintenanceKind = maintenanceKind.ifBlank { "صيانة دورية" },
                    operatorName = operatorName.trim(),
                    notes = notes.trim(),
                    createdAt = now
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteStationOperation(operationId: Long): Result<Unit> {
        return try {
            dao.deleteStationOperationById(operationId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Finance (Revenues, Expenses, Debts) ---
    suspend fun saveFinanceEntry(
        existingId: Long?,
        entryType: FinanceEntryType,
        category: String,
        title: String,
        amount: Double,
        entryDateMillis: Long,
        subscriberId: Long?,
        subscriberNameSnapshot: String,
        debtDirection: DebtDirection,
        isSettled: Boolean,
        notes: String
    ): Result<Unit> {
        return try {
            val cleanTitle = title.trim()
            if (cleanTitle.isBlank()) {
                return Result.failure(IllegalArgumentException("يرجى إدخال العنوان أو الاسم"))
            }
            if (amount < 0.0) {
                return Result.failure(IllegalArgumentException("يرجى إدخال مبلغ صحيح"))
            }
            val now = System.currentTimeMillis()
            if (existingId == null || existingId == 0L) {
                dao.insertFinanceEntry(
                    FinanceEntryEntity(
                        entryType = entryType.name,
                        category = category.trim(),
                        title = cleanTitle,
                        amount = amount,
                        entryDateMillis = entryDateMillis,
                        subscriberId = subscriberId,
                        subscriberNameSnapshot = subscriberNameSnapshot.trim(),
                        debtDirection = debtDirection.name,
                        isSettled = if (entryType == FinanceEntryType.DEBT) isSettled else false,
                        settledAtMillis = if (entryType == FinanceEntryType.DEBT && isSettled) now else null,
                        notes = notes.trim(),
                        createdAt = now,
                        updatedAt = now
                    )
                )
            } else {
                val existing = dao.getFinanceEntryById(existingId)
                    ?: return Result.failure(IllegalStateException("القيد المالي غير موجود"))
                dao.updateFinanceEntry(
                    existing.copy(
                        entryType = entryType.name,
                        category = category.trim(),
                        title = cleanTitle,
                        amount = amount,
                        entryDateMillis = entryDateMillis,
                        subscriberId = subscriberId,
                        subscriberNameSnapshot = subscriberNameSnapshot.trim(),
                        debtDirection = debtDirection.name,
                        isSettled = if (entryType == FinanceEntryType.DEBT) isSettled else false,
                        settledAtMillis = if (entryType == FinanceEntryType.DEBT && isSettled) (existing.settledAtMillis ?: now) else null,
                        notes = notes.trim(),
                        updatedAt = now
                    )
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleDebtSettled(entry: FinanceEntryEntity): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            val newSettled = !entry.isSettled
            dao.updateFinanceEntry(
                entry.copy(
                    isSettled = newSettled,
                    settledAtMillis = if (newSettled) now else null,
                    updatedAt = now
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteFinanceEntry(entryId: Long): Result<Unit> {
        return try {
            dao.deleteFinanceEntryById(entryId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportMonthlyFinancePdfToUri(
        context: Context,
        uri: Uri,
        payload: MonthlyFinancePdfPayload
    ): Result<Unit> = FinancePdfGenerator.writeMonthlyPdfToUri(context, uri, payload)

    suspend fun shareMonthlyFinancePdf(
        context: Context,
        payload: MonthlyFinancePdfPayload
    ): Result<Unit> = FinancePdfGenerator.shareMonthlyPdf(context, payload)

    // --- Subscribers CRUD ---
    suspend fun saveSubscriber(
        existingId: Long?,
        tankNumber: Int,
        fullName: String,
        phone: String,
        zone: String,
        tankCapacityLiters: Int,
        isExternalTank: Boolean = false,
        monthlyFee: Double,
        currentBalanceDue: Double,
        supplyIntervalDays: Int,
        nextSupplyEpochMillis: Long?,
        active: Boolean,
        notes: String,
        photoPath: String,
        locationAddress: String,
        latitude: Double?,
        longitude: Double?,
        planId: Long?,
        planNameSnapshot: String
    ): Result<Unit> {
        return try {
            val duplicate = dao.getSubscriberByTankNumber(tankNumber)
            if (duplicate != null && duplicate.id != existingId) {
                return Result.failure(IllegalArgumentException("رقم الخزان #$tankNumber مسجل لمشترك آخر (${duplicate.fullName})"))
            }
            val now = System.currentTimeMillis()
            if (existingId == null || existingId == 0L) {
                val scheduledAt = nextSupplyEpochMillis ?: now
                val entity = SubscriberEntity(
                    tankNumber = tankNumber,
                    fullName = fullName.trim(),
                    phone = phone.trim(),
                    zone = zone.trim(),
                    tankCapacityLiters = tankCapacityLiters.coerceAtLeast(50),
                    isExternalTank = isExternalTank,
                    monthlyFee = monthlyFee.coerceAtLeast(0.0),
                    currentBalanceDue = currentBalanceDue.coerceAtLeast(0.0),
                    supplyIntervalDays = supplyIntervalDays.coerceAtLeast(1),
                    lastSupplyEpochMillis = null,
                    nextSupplyEpochMillis = if (active) scheduledAt else null,
                    active = active,
                    notes = notes.trim(),
                    photoPath = photoPath.trim(),
                    locationAddress = locationAddress.trim(),
                    latitude = latitude,
                    longitude = longitude,
                    planId = planId,
                    planNameSnapshot = planNameSnapshot.trim(),
                    createdAt = now,
                    updatedAt = now
                )
                dao.createSubscriberWithInitialSchedule(entity, scheduleNow = true)
            } else {
                val existing = dao.getSubscriberById(existingId)
                    ?: return Result.failure(IllegalStateException("تعذر العثور على سجل المشترك"))
                val cleanInterval = supplyIntervalDays.coerceAtLeast(1)
                val adjustedNext = when {
                    !active -> null
                    existing.lastSupplyEpochMillis != null &&
                        existing.lastSupplyEpochMillis > 0L &&
                        existing.supplyIntervalDays != cleanInterval &&
                        (nextSupplyEpochMillis == null || nextSupplyEpochMillis == existing.nextSupplyEpochMillis) -> {
                        existing.lastSupplyEpochMillis + (cleanInterval * 86_400_000L)
                    }
                    else -> nextSupplyEpochMillis ?: existing.nextSupplyEpochMillis
                }
                dao.updateSubscriber(
                    existing.copy(
                        tankNumber = tankNumber,
                        fullName = fullName.trim(),
                        phone = phone.trim(),
                        zone = zone.trim(),
                        tankCapacityLiters = tankCapacityLiters.coerceAtLeast(50),
                        isExternalTank = isExternalTank,
                        monthlyFee = monthlyFee.coerceAtLeast(0.0),
                        currentBalanceDue = currentBalanceDue.coerceAtLeast(0.0),
                        supplyIntervalDays = cleanInterval,
                        nextSupplyEpochMillis = adjustedNext,
                        active = active,
                        notes = notes.trim(),
                        photoPath = photoPath.trim(),
                        locationAddress = locationAddress.trim(),
                        latitude = latitude,
                        longitude = longitude,
                        planId = planId,
                        planNameSnapshot = planNameSnapshot.trim(),
                        updatedAt = now
                    )
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteSubscriber(subscriberId: Long): Result<Unit> {
        return try {
            dao.deleteSubscriberById(subscriberId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun purgeAutoGeneratedDummySubscribers(): Int {
        return try {
            dao.deleteAutoGeneratedDummySubscribers()
        } catch (_: Exception) {
            0
        }
    }

    suspend fun recordPayment(
        subscriberId: Long,
        amount: Double,
        paymentDateMillis: Long,
        method: String,
        receiptNumber: String,
        notes: String
    ): Result<Unit> {
        return try {
            if (amount <= 0.0) {
                return Result.failure(IllegalArgumentException("يجب أن يكون مبلغ الدفعة أكبر من صفر"))
            }
            dao.recordPaymentAndAdjustBalance(
                subscriberId = subscriberId,
                amount = amount,
                paymentDateMillis = paymentDateMillis,
                method = method.ifBlank { "نقدي" },
                receiptNumber = receiptNumber.trim(),
                notes = notes.trim()
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePayment(paymentId: Long): Result<Unit> {
        return try {
            dao.deletePaymentAndRevertBalance(paymentId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addChargeToSubscriber(subscriberId: Long, amount: Double): Result<Unit> {
        return try {
            if (amount <= 0.0) {
                return Result.failure(IllegalArgumentException("يجب أن يكون المبلغ أكبر من صفر"))
            }
            dao.addBalanceChargeToSubscriber(subscriberId, amount)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun applyMonthlyFeeToAllActive(): Result<Int> {
        return try {
            val count = dao.applyMonthlyFeeToAllActive()
            Result.success(count)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun completeSupply(
        supplyRecordId: Long?,
        subscriberId: Long,
        quantityLiters: Int,
        chargeAmount: Double,
        driverOrOperator: String,
        notes: String
    ): Result<Unit> {
        return try {
            dao.completeSupplyAndScheduleNext(
                supplyRecordId = supplyRecordId,
                subscriberId = subscriberId,
                quantityLiters = quantityLiters.coerceAtLeast(0),
                chargeAmount = chargeAmount.coerceAtLeast(0.0),
                driverOrOperator = driverOrOperator.trim(),
                notes = notes.trim()
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun skipSupplyRecord(recordId: Long): Result<Unit> {
        return try {
            val existing = dao.getSupplyRecordById(recordId)
                ?: return Result.failure(IllegalStateException("السجل غير موجود"))
            dao.updateSupplyRecord(existing.copy(status = SupplyStatus.SKIPPED.name))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun rescheduleSubscriber(
        subscriberId: Long,
        newScheduledMillis: Long,
        notes: String
    ): Result<Unit> {
        return try {
            val sub = dao.getSubscriberById(subscriberId)
                ?: return Result.failure(IllegalStateException("المشترك غير موجود"))
            dao.deletePendingSupplyForSubscriber(subscriberId)
            dao.insertSupplyRecord(
                SupplyRecordEntity(
                    subscriberId = sub.id,
                    tankNumberSnapshot = sub.tankNumber,
                    subscriberNameSnapshot = sub.fullName,
                    zoneSnapshot = sub.zone,
                    scheduledDateEpochMillis = newScheduledMillis,
                    status = SupplyStatus.PENDING.name,
                    quantityLiters = sub.tankCapacityLiters,
                    chargeAmount = 0.0,
                    notes = notes.trim().ifBlank { "جدولة يدوية" }
                )
            )
            dao.updateSubscriber(
                sub.copy(
                    nextSupplyEpochMillis = newScheduledMillis,
                    updatedAt = System.currentTimeMillis()
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun renewOrUpdateSubscription(
        subscriberId: Long,
        intervalDays: Int,
        renewFromToday: Boolean
    ): Result<Unit> {
        return try {
            dao.renewOrUpdateSubscriberSubscription(
                subscriberId = subscriberId,
                intervalDays = intervalDays,
                renewFromToday = renewFromToday
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Backup, Export, Import ---
    suspend fun exportFullBackupToUri(context: Context, uri: Uri): Result<Triple<Int, Int, Int>> {
        return try {
            val settings = settingsStore.stationSettingsFlow.first()
            val subs = dao.getAllSubscribersOnce()
            val pays = dao.getAllPaymentsOnce()
            val schs = dao.getAllSupplyRecordsOnce()
            val plans = dao.getAllPlansOnce()
            val staff = dao.getAllStaffOnce()
            val ops = dao.getAllStationOperationsOnce()
            val finance = dao.getAllFinanceEntriesOnce()
            val json = BackupExportManager.serializeFullBackupJson(settings, subs, pays, schs, plans, staff, ops, finance)
            BackupExportManager.writeTextToUri(context, uri, json).getOrThrow()
            settingsStore.recordLocalBackupTimestamp()
            Result.success(Triple(subs.size, pays.size, schs.size))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun shareFullBackup(context: Context): Result<Unit> {
        return try {
            val settings = settingsStore.stationSettingsFlow.first()
            val subs = dao.getAllSubscribersOnce()
            val pays = dao.getAllPaymentsOnce()
            val schs = dao.getAllSupplyRecordsOnce()
            val plans = dao.getAllPlansOnce()
            val staff = dao.getAllStaffOnce()
            val ops = dao.getAllStationOperationsOnce()
            val finance = dao.getAllFinanceEntriesOnce()
            val json = BackupExportManager.serializeFullBackupJson(settings, subs, pays, schs, plans, staff, ops, finance)
            val filename = BackupExportManager.buildTimestampedFilename("supra_backup", "json")
            BackupExportManager.shareTextAsFile(
                context = context,
                filename = filename,
                mimeType = "application/json",
                content = json,
                chooserTitle = "مشاركة نسخة سوبرا الاحتياطية"
            ).getOrThrow()
            settingsStore.recordLocalBackupTimestamp()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun readAndParseBackupUri(context: Context, uri: Uri): Result<ParsedBackupPayload> {
        val raw = BackupExportManager.readTextFromUri(context, uri).getOrElse {
            return Result.failure(it)
        }
        return BackupExportManager.parseFullBackupJson(raw)
    }

    suspend fun restoreFromParsedBackup(payload: ParsedBackupPayload): Result<Unit> {
        return try {
            dao.replaceAllDataFromBackup(
                subscribers = payload.subscribers,
                payments = payload.payments,
                schedules = payload.schedules,
                plans = payload.plans,
                staff = payload.staff,
                stationOperations = payload.stationOperations,
                financeEntries = payload.financeEntries
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportCsvToUri(context: Context, uri: Uri, reportType: ReportType): Result<Int> {
        return try {
            val settings = settingsStore.stationSettingsFlow.first()
            val (csv, count) = when (reportType) {
                ReportType.SUBSCRIBERS -> {
                    val list = dao.getAllSubscribersOnce()
                    BackupExportManager.buildSubscribersCsv(list, settings.currencyLabel) to list.size
                }
                ReportType.PAYMENTS -> {
                    val list = dao.getAllPaymentsOnce()
                    BackupExportManager.buildPaymentsCsv(list, settings.currencyLabel) to list.size
                }
                ReportType.SCHEDULES -> {
                    val list = dao.getAllSupplyRecordsOnce()
                    BackupExportManager.buildSchedulesCsv(list, settings.currencyLabel) to list.size
                }
                ReportType.MAINTENANCE -> {
                    val list = dao.getAllStationOperationsOnce()
                    BackupExportManager.buildStationOperationsCsv(list) to list.size
                }
                ReportType.FINANCE -> {
                    val list = dao.getAllFinanceEntriesOnce()
                    BackupExportManager.buildFinanceCsv(list, settings.currencyLabel) to list.size
                }
            }
            BackupExportManager.writeTextToUri(context, uri, csv).getOrThrow()
            Result.success(count)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun shareCsvReport(context: Context, reportType: ReportType): Result<Unit> {
        return try {
            val settings = settingsStore.stationSettingsFlow.first()
            val (csv, prefix) = when (reportType) {
                ReportType.SUBSCRIBERS -> {
                    val list = dao.getAllSubscribersOnce()
                    BackupExportManager.buildSubscribersCsv(list, settings.currencyLabel) to "supra_subscribers"
                }
                ReportType.PAYMENTS -> {
                    val list = dao.getAllPaymentsOnce()
                    BackupExportManager.buildPaymentsCsv(list, settings.currencyLabel) to "supra_payments"
                }
                ReportType.SCHEDULES -> {
                    val list = dao.getAllSupplyRecordsOnce()
                    BackupExportManager.buildSchedulesCsv(list, settings.currencyLabel) to "supra_schedules"
                }
                ReportType.MAINTENANCE -> {
                    val list = dao.getAllStationOperationsOnce()
                    BackupExportManager.buildStationOperationsCsv(list) to "supra_maintenance"
                }
                ReportType.FINANCE -> {
                    val list = dao.getAllFinanceEntriesOnce()
                    BackupExportManager.buildFinanceCsv(list, settings.currencyLabel) to "supra_finance"
                }
            }
            val filename = BackupExportManager.buildTimestampedFilename(prefix, "csv")
            BackupExportManager.shareTextAsFile(
                context = context,
                filename = filename,
                mimeType = "text/csv",
                content = csv,
                chooserTitle = "مشاركة تقرير سوبرا"
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Settings & Cached Session ---
    suspend fun updateStationSettings(
        stationName: String,
        currencyLabel: String,
        defaultMonthlyFee: Double,
        defaultCapacityLiters: Int,
        defaultIsExternalTank: Boolean,
        defaultIntervalDays: Int,
        defaultLandmark: String,
        defaultAreaAddress: String,
        defaultPlanId: Long,
        stationLogoPath: String? = null,
        stationHeroPath: String? = null
    ) {
        settingsStore.updateStationSettings(
            stationName = stationName,
            currencyLabel = currencyLabel,
            defaultMonthlyFee = defaultMonthlyFee,
            defaultCapacityLiters = defaultCapacityLiters,
            defaultIsExternalTank = defaultIsExternalTank,
            defaultIntervalDays = defaultIntervalDays,
            defaultLandmark = defaultLandmark,
            defaultAreaAddress = defaultAreaAddress,
            defaultPlanId = defaultPlanId,
            stationLogoPath = stationLogoPath,
            stationHeroPath = stationHeroPath
        )
    }

    suspend fun updateStationBranding(
        stationName: String? = null,
        stationLogoPath: String? = null,
        stationHeroPath: String? = null
    ) {
        settingsStore.updateStationBranding(
            stationName = stationName,
            stationLogoPath = stationLogoPath,
            stationHeroPath = stationHeroPath
        )
    }

    suspend fun selectDefaultPlanInSettings(plan: SubscriptionPlanEntity?) {
        if (plan == null) {
            settingsStore.setDefaultPlanSelection(planId = 0L)
        } else {
            settingsStore.setDefaultPlanSelection(
                planId = plan.id,
                capacityLiters = plan.capacityLiters,
                isExternalTank = plan.isExternalTank,
                price = plan.price,
                intervalDays = plan.supplyIntervalDays
            )
        }
    }

    suspend fun saveCachedSession(uid: String, displayName: String, email: String) {
        settingsStore.saveCachedGoogleSession(uid, displayName, email)
    }

    suspend fun clearCachedSession() {
        settingsStore.clearCachedGoogleSession()
    }

    // --- Email & Cloud Sync (Firestore) ---
    suspend fun hasAnyLocalStationData(): Boolean = dao.getTotalStationRecordCount() > 0

    suspend fun setAutoSyncEnabled(enabled: Boolean) {
        settingsStore.setAutoSyncEnabled(enabled)
    }

    suspend fun markPendingCloudSync(pending: Boolean) {
        settingsStore.markPendingCloudSync(pending)
    }

    suspend fun syncToCloud(): Result<CloudSyncSummary> {
        val settings = settingsStore.stationSettingsFlow.first()
        val subs = dao.getAllSubscribersOnce()
        val pays = dao.getAllPaymentsOnce()
        val schs = dao.getAllSupplyRecordsOnce()
        val plans = dao.getAllPlansOnce()
        val staff = dao.getAllStaffOnce()
        val ops = dao.getAllStationOperationsOnce()
        val finance = dao.getAllFinanceEntriesOnce()
        val res = cloudBackupRepo.uploadLocalSnapshotToCloud(
            settings = settings,
            subscribers = subs,
            payments = pays,
            schedules = schs,
            plans = plans,
            staff = staff,
            stationOperations = ops,
            financeEntries = finance
        )
        res.onSuccess { summary ->
            settingsStore.recordCloudSyncTimestamp(
                millis = summary.syncedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
                email = summary.ownerEmail
            )
        }
        return res
    }

    suspend fun fetchCloudMeta(): Result<CloudSyncSummary?> = cloudBackupRepo.fetchCloudSnapshotMeta()

    suspend fun restoreFromCloud(): Result<CloudSyncSummary> {
        val cloudRes = cloudBackupRepo.restoreFromCloudSnapshot().getOrElse {
            return Result.failure(it)
        }
        return try {
            dao.replaceAllDataFromBackup(
                subscribers = cloudRes.subscribers,
                payments = cloudRes.payments,
                schedules = cloudRes.schedules,
                plans = cloudRes.plans,
                staff = cloudRes.staff,
                stationOperations = cloudRes.stationOperations,
                financeEntries = cloudRes.financeEntries,
                clearSecondaryTablesIfEmpty = true
            )
            if (cloudRes.settings != null) {
                settingsStore.applyRestoredSettingsFromCloud(
                    cloudSettings = cloudRes.settings,
                    syncedMillis = System.currentTimeMillis(),
                    email = cloudRes.ownerEmail
                )
            } else {
                settingsStore.recordCloudSyncTimestamp(email = cloudRes.ownerEmail)
            }
            Result.success(
                CloudSyncSummary(
                    stationName = cloudRes.stationName,
                    ownerEmail = cloudRes.ownerEmail,
                    subscriberCount = cloudRes.subscribers.size,
                    paymentCount = cloudRes.payments.size,
                    scheduleCount = cloudRes.schedules.size,
                    planCount = cloudRes.plans.size,
                    staffCount = cloudRes.staff.size,
                    operationCount = cloudRes.stationOperations.size,
                    financeCount = cloudRes.financeEntries.size,
                    syncedAtMillis = cloudRes.syncedAtMillis
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

enum class ReportType(val arabicTitle: String, val filePrefix: String) {
    SUBSCRIBERS("تقرير المشتركين والأرصدة", "supra_subscribers"),
    FINANCE("التقرير المالي (الإيرادات والتكاليف والديون)", "supra_finance"),
    PAYMENTS("كشف الدفعات والتحصيل", "supra_payments"),
    SCHEDULES("جدول التجهيز", "supra_schedules"),
    MAINTENANCE("سجل صيانة المحطة والفلاتر والغسيل وTDS", "supra_maintenance")
}
