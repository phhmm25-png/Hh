package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SubscriberEntity::class,
        PaymentEntity::class,
        SupplyRecordEntity::class,
        SubscriptionPlanEntity::class,
        StaffMemberEntity::class,
        StationOperationEntity::class,
        FinanceEntryEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class SupraDatabase : RoomDatabase() {
    abstract fun supraDao(): SupraDao

    companion object {
        @Volatile
        private var INSTANCE: SupraDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE subscribers ADD COLUMN photoPath TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE subscribers ADD COLUMN locationAddress TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE subscribers ADD COLUMN latitude REAL")
                db.execSQL("ALTER TABLE subscribers ADD COLUMN longitude REAL")
                db.execSQL("ALTER TABLE subscribers ADD COLUMN planId INTEGER")
                db.execSQL("ALTER TABLE subscribers ADD COLUMN planNameSnapshot TEXT NOT NULL DEFAULT ''")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `subscription_plans` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `capacityLiters` INTEGER NOT NULL,
                        `price` REAL NOT NULL,
                        `supplyIntervalDays` INTEGER NOT NULL,
                        `description` TEXT NOT NULL,
                        `active` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `staff_members` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `fullName` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `roleTitle` TEXT NOT NULL,
                        `pinCode` TEXT NOT NULL,
                        `isManager` INTEGER NOT NULL,
                        `active` INTEGER NOT NULL,
                        `canManageSubscribers` INTEGER NOT NULL,
                        `canRecordPayments` INTEGER NOT NULL,
                        `canExecuteSupply` INTEGER NOT NULL,
                        `canViewReportsBackup` INTEGER NOT NULL,
                        `canDeleteRecords` INTEGER NOT NULL,
                        `canEditSettingsAndStaff` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `station_operations` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `operationType` TEXT NOT NULL,
                        `recordedAtMillis` INTEGER NOT NULL,
                        `reminderIntervalDays` INTEGER,
                        `tdsPpm` REAL,
                        `tdsQualityLabel` TEXT NOT NULL,
                        `maintenanceKind` TEXT NOT NULL,
                        `operatorName` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_station_operations_operationType` ON `station_operations` (`operationType`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_station_operations_recordedAtMillis` ON `station_operations` (`recordedAtMillis`)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE subscribers ADD COLUMN isExternalTank INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE subscription_plans ADD COLUMN isExternalTank INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE subscription_plans ADD COLUMN tankTypeLabel TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `finance_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `entryType` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `entryDateMillis` INTEGER NOT NULL,
                        `subscriberId` INTEGER,
                        `subscriberNameSnapshot` TEXT NOT NULL,
                        `debtDirection` TEXT NOT NULL,
                        `isSettled` INTEGER NOT NULL,
                        `settledAtMillis` INTEGER,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_finance_entries_entryType` ON `finance_entries` (`entryType`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_finance_entries_entryDateMillis` ON `finance_entries` (`entryDateMillis`)")
            }
        }

        fun getInstance(context: Context): SupraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SupraDatabase::class.java,
                    "supra_station_sajjad_aroo.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
