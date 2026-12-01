package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "subscription_plans")
data class SubscriptionPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val capacityLiters: Int = 500,
    val isExternalTank: Boolean = false,
    val tankTypeLabel: String = "",
    val price: Double = 0.0,
    val supplyIntervalDays: Int = 30,
    val description: String = "",
    val active: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "staff_members")
data class StaffMemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val fullName: String,
    val phone: String = "",
    val roleTitle: String = "موظف",
    val pinCode: String = "",
    val isManager: Boolean = false,
    val active: Boolean = true,
    val canManageSubscribers: Boolean = true,
    val canRecordPayments: Boolean = true,
    val canExecuteSupply: Boolean = true,
    val canViewReportsBackup: Boolean = false,
    val canDeleteRecords: Boolean = false,
    val canEditSettingsAndStaff: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "subscribers",
    indices = [
        Index(value = ["tankNumber"], unique = true),
        Index(value = ["zone"]),
        Index(value = ["active"]),
        Index(value = ["nextSupplyEpochMillis"])
    ]
)
data class SubscriberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val tankNumber: Int,
    val fullName: String,
    val phone: String = "",
    val zone: String = "",
    val tankCapacityLiters: Int = 500,
    val isExternalTank: Boolean = false,
    val monthlyFee: Double = 0.0,
    val currentBalanceDue: Double = 0.0,
    val supplyIntervalDays: Int = 30,
    val lastSupplyEpochMillis: Long? = null,
    val nextSupplyEpochMillis: Long? = null,
    val active: Boolean = true,
    val notes: String = "",
    val photoPath: String = "",
    val locationAddress: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val planId: Long? = null,
    val planNameSnapshot: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = SubscriberEntity::class,
            parentColumns = ["id"],
            childColumns = ["subscriberId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["subscriberId"]),
        Index(value = ["paymentDateEpochMillis"])
    ]
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val subscriberId: Long,
    val tankNumberSnapshot: Int,
    val subscriberNameSnapshot: String,
    val amount: Double,
    val paymentDateEpochMillis: Long = System.currentTimeMillis(),
    val paymentMethod: String = "نقدي",
    val receiptNumber: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

enum class SupplyStatus(val arabicLabel: String) {
    PENDING("مجدول"),
    COMPLETED("تم التجهيز"),
    SKIPPED("مؤجل");

    companion object {
        fun fromRaw(raw: String?): SupplyStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Entity(
    tableName = "supply_records",
    foreignKeys = [
        ForeignKey(
            entity = SubscriberEntity::class,
            parentColumns = ["id"],
            childColumns = ["subscriberId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["subscriberId"]),
        Index(value = ["status"]),
        Index(value = ["scheduledDateEpochMillis"])
    ]
)
data class SupplyRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val subscriberId: Long,
    val tankNumberSnapshot: Int,
    val subscriberNameSnapshot: String,
    val zoneSnapshot: String = "",
    val scheduledDateEpochMillis: Long,
    val completedDateEpochMillis: Long? = null,
    val status: String = SupplyStatus.PENDING.name,
    val quantityLiters: Int = 500,
    val chargeAmount: Double = 0.0,
    val driverOrOperator: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

enum class StationOperationType(val arabicLabel: String) {
    FILTER_CHANGE("تبديل فلاتر"),
    CHEMICAL_WASH("غسيل كيميائي"),
    TDS_CHECK("فحص TDS"),
    STATION_MAINTENANCE("صيانة محطة");

    companion object {
        fun fromRaw(raw: String?): StationOperationType =
            entries.firstOrNull { it.name == raw } ?: STATION_MAINTENANCE
    }
}

@Entity(
    tableName = "station_operations",
    indices = [
        Index(value = ["operationType"]),
        Index(value = ["recordedAtMillis"])
    ]
)
data class StationOperationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val operationType: String,
    val recordedAtMillis: Long = System.currentTimeMillis(),
    val reminderIntervalDays: Int? = null,
    val tdsPpm: Double? = null,
    val tdsQualityLabel: String = "",
    val maintenanceKind: String = "",
    val operatorName: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

enum class FinanceEntryType(val arabicLabel: String) {
    REVENUE("الإيرادات"),
    EXPENSE("التكاليف"),
    DEBT("الديون");

    companion object {
        fun fromRaw(raw: String?): FinanceEntryType =
            entries.firstOrNull { it.name == raw } ?: REVENUE
    }
}

enum class DebtDirection(val arabicLabel: String) {
    RECEIVABLE("لك"),
    PAYABLE("عليك");

    companion object {
        fun fromRaw(raw: String?): DebtDirection =
            entries.firstOrNull { it.name == raw } ?: RECEIVABLE
    }
}

@Entity(
    tableName = "finance_entries",
    indices = [
        Index(value = ["entryType"]),
        Index(value = ["entryDateMillis"])
    ]
)
data class FinanceEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val entryType: String,
    val category: String = "",
    val title: String,
    val amount: Double,
    val entryDateMillis: Long = System.currentTimeMillis(),
    val subscriberId: Long? = null,
    val subscriberNameSnapshot: String = "",
    val debtDirection: String = DebtDirection.RECEIVABLE.name,
    val isSettled: Boolean = false,
    val settledAtMillis: Long? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
