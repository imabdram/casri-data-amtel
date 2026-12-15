package com.amtel.autorecharge.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.amtel.autorecharge.data.local.dao.BundleDao
import com.amtel.autorecharge.data.local.dao.AmtelSalesEventDao
import com.amtel.autorecharge.data.local.dao.CustomerDao
import com.amtel.autorecharge.data.local.dao.CustomerSyncOutboxDao
import com.amtel.autorecharge.data.local.dao.CustomerSyncStateDao
import com.amtel.autorecharge.data.local.dao.ExternalRechargeDao
import com.amtel.autorecharge.data.local.dao.IgnoredNumberDao
import com.amtel.autorecharge.data.local.dao.TransactionDao
import com.amtel.autorecharge.data.local.dao.UnknownPaymentDao
import com.amtel.autorecharge.data.local.entity.BundleEntity
import com.amtel.autorecharge.data.local.entity.AmtelSalesEventEntity
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity
import com.amtel.autorecharge.data.local.entity.CustomerSyncStateEntity
import com.amtel.autorecharge.data.local.entity.ExternalRechargeEntity
import com.amtel.autorecharge.data.local.entity.IgnoredNumberEntity
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity

@Database(
    entities = [
        CustomerEntity::class,
        TransactionEntity::class,
        UnknownPaymentEntity::class,
        IgnoredNumberEntity::class,
        BundleEntity::class,
        ExternalRechargeEntity::class,
        AmtelSalesEventEntity::class,
        CustomerSyncOutboxEntity::class,
        CustomerSyncStateEntity::class
    ],
    version = 7,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun customerDao(): CustomerDao
    abstract fun customerSyncOutboxDao(): CustomerSyncOutboxDao
    abstract fun customerSyncStateDao(): CustomerSyncStateDao
    abstract fun transactionDao(): TransactionDao
    abstract fun unknownPaymentDao(): UnknownPaymentDao
    abstract fun ignoredNumberDao(): IgnoredNumberDao
    abstract fun bundleDao(): BundleDao
    abstract fun externalRechargeDao(): ExternalRechargeDao
    abstract fun amtelSalesEventDao(): AmtelSalesEventDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bundle_options` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `plan` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `label` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL DEFAULT 1
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_bundle_options_plan_amount` ON `bundle_options` (`plan`, `amount`)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `external_recharges` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `confirmationRef` TEXT NOT NULL,
                        `rechargeNumber` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `newEvcBalance` REAL NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_external_recharges_confirmationRef` ON `external_recharges` (`confirmationRef`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_external_recharges_rechargeNumber_amount_timestamp` ON `external_recharges` (`rechargeNumber`, `amount`, `timestamp`)"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `providerEventTimestamp` INTEGER")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `receivedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `fingerprint` TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE `transactions` SET `receivedAt` = `timestamp` WHERE `receivedAt` = 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_fingerprint` ON `transactions` (`fingerprint`)")

                db.execSQL("ALTER TABLE `unknown_payments` ADD COLUMN `providerEventTimestamp` INTEGER")
                db.execSQL("ALTER TABLE `unknown_payments` ADD COLUMN `receivedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `unknown_payments` ADD COLUMN `fingerprint` TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE `unknown_payments` SET `receivedAt` = `timestamp` WHERE `receivedAt` = 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_unknown_payments_fingerprint` ON `unknown_payments` (`fingerprint`)")

                db.execSQL("ALTER TABLE `external_recharges` ADD COLUMN `providerEventTimestamp` INTEGER")
                db.execSQL("ALTER TABLE `external_recharges` ADD COLUMN `receivedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `external_recharges` SET `receivedAt` = `timestamp` WHERE `receivedAt` = 0")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_status_timestamp` ON `transactions` (`status`, `timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_rechargeNumber_amount_status_timestamp` ON `transactions` (`rechargeNumber`, `amount`, `status`, `timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_unknown_payments_isDismissed_timestamp` ON `unknown_payments` (`isDismissed`, `timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_external_recharges_rechargeNumber_timestamp` ON `external_recharges` (`rechargeNumber`, `timestamp`)")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `amtel_sales_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `eventRef` TEXT NOT NULL,
                        `reversedRef` TEXT,
                        `rechargeNumber` TEXT,
                        `amount` REAL NOT NULL,
                        `isReversal` INTEGER NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `providerEventTimestamp` INTEGER,
                        `receivedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_amtel_sales_events_eventRef` ON `amtel_sales_events` (`eventRef`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_amtel_sales_events_timestamp` ON `amtel_sales_events` (`timestamp`)")
            }
        }

        val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
    }
}
