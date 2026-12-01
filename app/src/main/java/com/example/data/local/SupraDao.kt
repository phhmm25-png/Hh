package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SupraDao {
    // --- Subscription Plans ---
    @Query("SELECT * FROM subscription_plans ORDER BY price ASC, capacityLiters ASC")
    fun observeAllPlans(): Flow<List<SubscriptionPlanEntity>>

    @Query("SELECT * FROM subscription_plans ORDER BY price ASC, capacityLiters ASC")
    suspend fun getAllPlansOnce(): List<SubscriptionPlanEntity>

    @Query("SELECT * FROM subscription_plans WHERE id = :id LIMIT 1")
    suspend fun getPlanById(id: Long): SubscriptionPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlan(plan: SubscriptionPlanEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlansReplace(plans: List<SubscriptionPlanEntity>)

    @Update
    suspend fun updatePlan(plan: SubscriptionPlanEntity)

    @Query("DELETE FROM subscription_plans WHERE id = :planId")
    suspend fun deletePlanById(planId: Long)

    @Query("UPDATE subscribers SET planId = NULL, planNameSnapshot = '' WHERE planId = :planId")
    suspend fun clearSubscriberPlanReferences(planId: Long)

    @Query(
        "UPDATE subscribers SET planNameSnapshot = :planName, tankCapacityLiters = :capacity, " +
            "isExternalTank = :isExternalTank, monthlyFee = :price, supplyIntervalDays = :intervalDays, " +
            "nextSupplyEpochMillis = CASE WHEN lastSupplyEpochMillis IS NOT NULL AND lastSupplyEpochMillis > 0 " +
            "THEN lastSupplyEpochMillis + (:intervalDays * 86400000) ELSE nextSupplyEpochMillis END, " +
            "updatedAt = :updatedAt " +
            "WHERE planId = :planId"
    )
    suspend fun applyPlanChangesToLinkedSubscribers(
        planId: Long,
        planName: String,
        capacity: Int,
        isExternalTank: Boolean,
        price: Double,
        intervalDays: Int,
        updatedAt: Long
    )

    @Transaction
    suspend fun deletePlanSafely(planId: Long) {
        clearSubscriberPlanReferences(planId)
        deletePlanById(planId)
    }

    // --- Staff Members & Permissions ---
    @Query("SELECT * FROM staff_members ORDER BY isManager DESC, fullName ASC")
    fun observeAllStaff(): Flow<List<StaffMemberEntity>>

    @Query("SELECT * FROM staff_members ORDER BY id ASC")
    suspend fun getAllStaffOnce(): List<StaffMemberEntity>

    @Query("SELECT * FROM staff_members WHERE id = :id LIMIT 1")
    suspend fun getStaffById(id: Long): StaffMemberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStaff(staff: StaffMemberEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStaffReplace(staff: List<StaffMemberEntity>)

    @Update
    suspend fun updateStaff(staff: StaffMemberEntity)

    @Query("DELETE FROM staff_members WHERE id = :staffId")
    suspend fun deleteStaffById(staffId: Long)

    // --- Subscribers ---
    @Query("SELECT * FROM subscribers ORDER BY tankNumber ASC")
    fun observeAllSubscribers(): Flow<List<SubscriberEntity>>

    @Query("SELECT * FROM subscribers ORDER BY tankNumber ASC")
    suspend fun getAllSubscribersOnce(): List<SubscriberEntity>

    @Query("SELECT * FROM subscribers WHERE id = :id LIMIT 1")
    suspend fun getSubscriberById(id: Long): SubscriberEntity?

    @Query("SELECT * FROM subscribers WHERE tankNumber = :tankNumber LIMIT 1")
    suspend fun getSubscriberByTankNumber(tankNumber: Int): SubscriberEntity?

    @Query("SELECT COALESCE(MAX(tankNumber), 0) FROM subscribers")
    suspend fun getMaxTankNumber(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSubscriber(subscriber: SubscriberEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSubscribersIgnore(subscribers: List<SubscriberEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubscribersReplace(subscribers: List<SubscriberEntity>)

    @Update
    suspend fun updateSubscriber(subscriber: SubscriberEntity)

    @Delete
    suspend fun deleteSubscriber(subscriber: SubscriberEntity)

    @Query("DELETE FROM subscribers WHERE id = :subscriberId")
    suspend fun deleteSubscriberById(subscriberId: Long)

    // --- Payments ---
    @Query("SELECT * FROM payments ORDER BY paymentDateEpochMillis DESC, id DESC")
    fun observeAllPayments(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE subscriberId = :subscriberId ORDER BY paymentDateEpochMillis DESC")
    fun observePaymentsForSubscriber(subscriberId: Long): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments ORDER BY paymentDateEpochMillis DESC")
    suspend fun getAllPaymentsOnce(): List<PaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: PaymentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPaymentsReplace(payments: List<PaymentEntity>)

    @Query("SELECT * FROM payments WHERE id = :paymentId LIMIT 1")
    suspend fun getPaymentById(paymentId: Long): PaymentEntity?

    @Query("DELETE FROM payments WHERE id = :paymentId")
    suspend fun deletePaymentById(paymentId: Long)

    // --- Supply Records ---
    @Query("SELECT * FROM supply_records ORDER BY scheduledDateEpochMillis ASC, id DESC")
    fun observeAllSupplyRecords(): Flow<List<SupplyRecordEntity>>

    @Query("SELECT * FROM supply_records WHERE subscriberId = :subscriberId ORDER BY COALESCE(completedDateEpochMillis, scheduledDateEpochMillis) DESC, id DESC")
    fun observeSupplyForSubscriber(subscriberId: Long): Flow<List<SupplyRecordEntity>>

    @Query("SELECT * FROM supply_records ORDER BY scheduledDateEpochMillis ASC")
    suspend fun getAllSupplyRecordsOnce(): List<SupplyRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSupplyRecord(record: SupplyRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSupplyRecordsReplace(records: List<SupplyRecordEntity>)

    @Update
    suspend fun updateSupplyRecord(record: SupplyRecordEntity)

    @Query("SELECT * FROM supply_records WHERE id = :recordId LIMIT 1")
    suspend fun getSupplyRecordById(recordId: Long): SupplyRecordEntity?

    @Query("DELETE FROM supply_records WHERE id = :recordId")
    suspend fun deleteSupplyRecordById(recordId: Long)

    @Query("DELETE FROM supply_records WHERE subscriberId = :subscriberId AND status = 'PENDING'")
    suspend fun deletePendingSupplyForSubscriber(subscriberId: Long)

    // --- Atomic Clear for Restore ---
    @Query("DELETE FROM supply_records")
    suspend fun clearAllSupplyRecords()

    @Query("DELETE FROM payments")
    suspend fun clearAllPayments()

    @Query("DELETE FROM subscribers")
    suspend fun clearAllSubscribers()

    @Query("DELETE FROM subscription_plans")
    suspend fun clearAllPlans()

    @Query("DELETE FROM staff_members")
    suspend fun clearAllStaff()

    // --- Station Maintenance, Filters, Chemical Wash & TDS ---
    @Query("SELECT * FROM station_operations ORDER BY recordedAtMillis DESC, id DESC")
    fun observeAllStationOperations(): Flow<List<StationOperationEntity>>

    @Query("SELECT * FROM station_operations ORDER BY recordedAtMillis DESC, id DESC")
    suspend fun getAllStationOperationsOnce(): List<StationOperationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStationOperation(operation: StationOperationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStationOperationsReplace(operations: List<StationOperationEntity>)

    @Query("DELETE FROM station_operations WHERE id = :operationId")
    suspend fun deleteStationOperationById(operationId: Long)

    @Query("DELETE FROM station_operations")
    suspend fun clearAllStationOperations()

    // --- Finance (Revenues, Expenses, Debts) ---
    @Query("SELECT * FROM finance_entries ORDER BY entryDateMillis DESC, id DESC")
    fun observeAllFinanceEntries(): Flow<List<FinanceEntryEntity>>

    @Query("SELECT * FROM finance_entries ORDER BY entryDateMillis DESC, id DESC")
    suspend fun getAllFinanceEntriesOnce(): List<FinanceEntryEntity>

    @Query("SELECT * FROM finance_entries WHERE id = :id LIMIT 1")
    suspend fun getFinanceEntryById(id: Long): FinanceEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFinanceEntry(entry: FinanceEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFinanceEntriesReplace(entries: List<FinanceEntryEntity>)

    @Update
    suspend fun updateFinanceEntry(entry: FinanceEntryEntity)

    @Query("DELETE FROM finance_entries WHERE id = :id")
    suspend fun deleteFinanceEntryById(id: Long)

    @Query("DELETE FROM finance_entries")
    suspend fun clearAllFinanceEntries()

    // --- Composite Transactions ---
    @Transaction
    suspend fun createSubscriberWithInitialSchedule(
        subscriber: SubscriberEntity,
        scheduleNow: Boolean
    ): Long {
        val newId = insertSubscriber(subscriber)
        if (subscriber.active) {
            val scheduledAt = subscriber.nextSupplyEpochMillis ?: System.currentTimeMillis()
            insertSupplyRecord(
                SupplyRecordEntity(
                    subscriberId = newId,
                    tankNumberSnapshot = subscriber.tankNumber,
                    subscriberNameSnapshot = subscriber.fullName,
                    zoneSnapshot = subscriber.zone,
                    scheduledDateEpochMillis = scheduledAt,
                    status = SupplyStatus.PENDING.name,
                    quantityLiters = subscriber.tankCapacityLiters,
                    chargeAmount = 0.0,
                    notes = if (scheduleNow) "جدولة أولية" else "جدولة تلقائية"
                )
            )
        }
        return newId
    }

    @Transaction
    suspend fun recordPaymentAndAdjustBalance(
        subscriberId: Long,
        amount: Double,
        paymentDateMillis: Long,
        method: String,
        receiptNumber: String,
        notes: String
    ): Long {
        val sub = getSubscriberById(subscriberId)
            ?: throw IllegalStateException("المشترك غير موجود")
        val updatedBalance = (sub.currentBalanceDue - amount).coerceAtLeast(0.0)
        val now = System.currentTimeMillis()
        updateSubscriber(
            sub.copy(
                currentBalanceDue = updatedBalance,
                updatedAt = now
            )
        )
        return insertPayment(
            PaymentEntity(
                subscriberId = sub.id,
                tankNumberSnapshot = sub.tankNumber,
                subscriberNameSnapshot = sub.fullName,
                amount = amount,
                paymentDateEpochMillis = paymentDateMillis,
                paymentMethod = method,
                receiptNumber = receiptNumber,
                notes = notes,
                createdAt = now
            )
        )
    }

    @Transaction
    suspend fun deletePaymentAndRevertBalance(paymentId: Long) {
        val payment = getPaymentById(paymentId) ?: return
        val sub = getSubscriberById(payment.subscriberId)
        if (sub != null) {
            updateSubscriber(
                sub.copy(
                    currentBalanceDue = sub.currentBalanceDue + payment.amount,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        deletePaymentById(paymentId)
    }

    @Transaction
    suspend fun addBalanceChargeToSubscriber(subscriberId: Long, chargeAmount: Double) {
        val sub = getSubscriberById(subscriberId) ?: return
        updateSubscriber(
            sub.copy(
                currentBalanceDue = sub.currentBalanceDue + chargeAmount,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    @Transaction
    suspend fun applyMonthlyFeeToAllActive(): Int {
        val allSubs = getAllSubscribersOnce()
        val now = System.currentTimeMillis()
        var updatedCount = 0
        for (sub in allSubs) {
            if (sub.active && sub.monthlyFee > 0.0) {
                updateSubscriber(
                    sub.copy(
                        currentBalanceDue = sub.currentBalanceDue + sub.monthlyFee,
                        updatedAt = now
                    )
                )
                updatedCount++
            }
        }
        return updatedCount
    }

    @Transaction
    suspend fun completeSupplyAndScheduleNext(
        supplyRecordId: Long?,
        subscriberId: Long,
        quantityLiters: Int,
        chargeAmount: Double,
        driverOrOperator: String,
        notes: String,
        completedAtMillis: Long = System.currentTimeMillis()
    ) {
        val sub = getSubscriberById(subscriberId)
            ?: throw IllegalStateException("المشترك غير موجود")
        val nextMillis = completedAtMillis + (sub.supplyIntervalDays.coerceAtLeast(1) * 86_400_000L)

        if (supplyRecordId != null) {
            val existing = getSupplyRecordById(supplyRecordId)
            if (existing != null) {
                updateSupplyRecord(
                    existing.copy(
                        status = SupplyStatus.COMPLETED.name,
                        completedDateEpochMillis = completedAtMillis,
                        quantityLiters = quantityLiters,
                        chargeAmount = chargeAmount,
                        driverOrOperator = driverOrOperator,
                        notes = if (notes.isNotBlank()) notes else existing.notes
                    )
                )
            }
        } else {
            deletePendingSupplyForSubscriber(subscriberId)
            insertSupplyRecord(
                SupplyRecordEntity(
                    subscriberId = sub.id,
                    tankNumberSnapshot = sub.tankNumber,
                    subscriberNameSnapshot = sub.fullName,
                    zoneSnapshot = sub.zone,
                    scheduledDateEpochMillis = completedAtMillis,
                    completedDateEpochMillis = completedAtMillis,
                    status = SupplyStatus.COMPLETED.name,
                    quantityLiters = quantityLiters,
                    chargeAmount = chargeAmount,
                    driverOrOperator = driverOrOperator,
                    notes = notes,
                    createdAt = completedAtMillis
                )
            )
        }

        deletePendingSupplyForSubscriber(subscriberId)

        if (sub.active) {
            insertSupplyRecord(
                SupplyRecordEntity(
                    subscriberId = sub.id,
                    tankNumberSnapshot = sub.tankNumber,
                    subscriberNameSnapshot = sub.fullName,
                    zoneSnapshot = sub.zone,
                    scheduledDateEpochMillis = nextMillis,
                    status = SupplyStatus.PENDING.name,
                    quantityLiters = sub.tankCapacityLiters,
                    chargeAmount = 0.0,
                    driverOrOperator = driverOrOperator,
                    notes = "مجدول تلقائياً بعد التجهيز"
                )
            )
        }

        updateSubscriber(
            sub.copy(
                lastSupplyEpochMillis = completedAtMillis,
                nextSupplyEpochMillis = if (sub.active) nextMillis else null,
                currentBalanceDue = sub.currentBalanceDue + chargeAmount,
                updatedAt = completedAtMillis
            )
        )
    }

    @Transaction
    suspend fun renewOrUpdateSubscriberSubscription(
        subscriberId: Long,
        intervalDays: Int,
        renewFromToday: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val sub = getSubscriberById(subscriberId)
            ?: throw IllegalStateException("المشترك غير موجود")
        val cleanInterval = intervalDays.coerceAtLeast(1)
        val newLastSupply = if (renewFromToday) nowMillis else sub.lastSupplyEpochMillis
        val baseMillis = newLastSupply?.takeIf { it > 0L } ?: nowMillis
        val newNextMillis = baseMillis + (cleanInterval * 86_400_000L)
        val shouldBeActive = if (renewFromToday) true else sub.active

        deletePendingSupplyForSubscriber(subscriberId)
        if (renewFromToday) {
            insertSupplyRecord(
                SupplyRecordEntity(
                    subscriberId = sub.id,
                    tankNumberSnapshot = sub.tankNumber,
                    subscriberNameSnapshot = sub.fullName,
                    zoneSnapshot = sub.zone,
                    scheduledDateEpochMillis = nowMillis,
                    completedDateEpochMillis = nowMillis,
                    status = SupplyStatus.COMPLETED.name,
                    quantityLiters = sub.tankCapacityLiters,
                    chargeAmount = 0.0,
                    driverOrOperator = "",
                    notes = "تجديد وترسة ($cleanInterval يوم)",
                    createdAt = nowMillis
                )
            )
        }
        if (shouldBeActive) {
            insertSupplyRecord(
                SupplyRecordEntity(
                    subscriberId = sub.id,
                    tankNumberSnapshot = sub.tankNumber,
                    subscriberNameSnapshot = sub.fullName,
                    zoneSnapshot = sub.zone,
                    scheduledDateEpochMillis = newNextMillis,
                    status = SupplyStatus.PENDING.name,
                    quantityLiters = sub.tankCapacityLiters,
                    chargeAmount = 0.0,
                    notes = if (renewFromToday) "تجديد الاشتراك ($cleanInterval يوم)" else "تحديث مدة الاشتراك ($cleanInterval يوم)",
                    createdAt = nowMillis
                )
            )
        }

        updateSubscriber(
            sub.copy(
                active = shouldBeActive,
                supplyIntervalDays = cleanInterval,
                lastSupplyEpochMillis = newLastSupply,
                nextSupplyEpochMillis = if (shouldBeActive) newNextMillis else null,
                updatedAt = nowMillis
            )
        )
    }

    @Query("DELETE FROM subscribers WHERE fullName LIKE 'مشترك خزان #%'")
    suspend fun deleteAutoGeneratedDummySubscribers(): Int

    @Query(
        "SELECT (SELECT COUNT(*) FROM subscribers) + " +
            "(SELECT COUNT(*) FROM station_operations) + " +
            "(SELECT COUNT(*) FROM subscription_plans) + " +
            "(SELECT COUNT(*) FROM finance_entries)"
    )
    suspend fun getTotalStationRecordCount(): Int

    @Transaction
    suspend fun replaceAllDataFromBackup(
        subscribers: List<SubscriberEntity>,
        payments: List<PaymentEntity>,
        schedules: List<SupplyRecordEntity>,
        plans: List<SubscriptionPlanEntity> = emptyList(),
        staff: List<StaffMemberEntity> = emptyList(),
        stationOperations: List<StationOperationEntity> = emptyList(),
        financeEntries: List<FinanceEntryEntity> = emptyList(),
        clearSecondaryTablesIfEmpty: Boolean = false
    ) {
        clearAllSupplyRecords()
        clearAllPayments()
        clearAllSubscribers()
        if (plans.isNotEmpty() || clearSecondaryTablesIfEmpty) {
            clearAllPlans()
            if (plans.isNotEmpty()) insertPlansReplace(plans)
        }
        if (staff.isNotEmpty() || clearSecondaryTablesIfEmpty) {
            clearAllStaff()
            if (staff.isNotEmpty()) insertStaffReplace(staff)
        }
        if (stationOperations.isNotEmpty() || clearSecondaryTablesIfEmpty) {
            clearAllStationOperations()
            if (stationOperations.isNotEmpty()) insertStationOperationsReplace(stationOperations)
        }
        if (financeEntries.isNotEmpty() || clearSecondaryTablesIfEmpty) {
            clearAllFinanceEntries()
            if (financeEntries.isNotEmpty()) insertFinanceEntriesReplace(financeEntries)
        }
        if (subscribers.isNotEmpty()) {
            insertSubscribersReplace(subscribers)
        }
        if (payments.isNotEmpty()) {
            insertPaymentsReplace(payments)
        }
        if (schedules.isNotEmpty()) {
            insertSupplyRecordsReplace(schedules)
        }
    }
}
