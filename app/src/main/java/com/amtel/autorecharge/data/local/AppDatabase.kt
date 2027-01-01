package com.amtel.autorecharge.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.amtel.autorecharge.data.local.dao.BundleDao
import com.amtel.autorecharge.data.local.dao.AmtelSalesEventDao
import com.amtel.autorecharge.data.local.dao.CustomerDao
import com.amtel.autorecharge.data.local.dao.CustomerSyncOutboxDao
import com.amtel.autorecharge.data.local.dao.CustomerSyncStateDao
import com.amtel.autorecharge.data.local.dao.DebtEventDao
import com.amtel.autorecharge.data.local.dao.ExternalRechargeDao
import com.amtel.autorecharge.data.local.dao.IgnoredNumberDao
import com.amtel.autorecharge.data.local.dao.PaymentFingerprintClaimDao
import com.amtel.autorecharge.data.local.dao.TransactionDao
import com.amtel.autorecharge.data.local.dao.UnknownPaymentDao
import com.amtel.autorecharge.data.local.dao.WalletBalanceDao
import com.amtel.autorecharge.data.local.entity.BundleEntity
import com.amtel.autorecharge.data.local.entity.AmtelSalesEventEntity
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity
import com.amtel.autorecharge.data.local.entity.CustomerSyncStateEntity
import com.amtel.autorecharge.data.local.entity.ExternalRechargeEntity
import com.amtel.autorecharge.data.local.entity.IgnoredNumberEntity
import com.amtel.autorecharge.data.local.entity.PaymentFingerprintClaimEntity
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.data.local.entity.WalletBalanceEntity
import com.amtel.autorecharge.data.local.entity.DebtEventEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.usecase.IncomingSmsDatabaseOps
import com.amtel.autorecharge.domain.ussd.UssdFormatter
import org.json.JSONObject
import java.util.UUID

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
        CustomerSyncStateEntity::class,
        PaymentFingerprintClaimEntity::class,
        WalletBalanceEntity::class,
        DebtEventEntity::class
    ],
    version = 18,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase(), IncomingSmsDatabaseOps {
    abstract fun customerDao(): CustomerDao
    abstract fun customerSyncOutboxDao(): CustomerSyncOutboxDao
    abstract fun customerSyncStateDao(): CustomerSyncStateDao
    abstract fun transactionDao(): TransactionDao
    abstract fun unknownPaymentDao(): UnknownPaymentDao
    abstract fun ignoredNumberDao(): IgnoredNumberDao
    abstract fun bundleDao(): BundleDao
    abstract fun externalRechargeDao(): ExternalRechargeDao
    abstract fun amtelSalesEventDao(): AmtelSalesEventDao
    abstract fun paymentFingerprintClaimDao(): PaymentFingerprintClaimDao
    abstract fun walletBalanceDao(): WalletBalanceDao
    abstract fun debtEventDao(): DebtEventDao

    override suspend fun <T> runInTransaction(block: suspend () -> T): T =
        withTransaction { block() }

    override suspend fun findTransactionByUniqueKey(key: String): TransactionEntity? =
        transactionDao().getByUniqueKey(key)

    override suspend fun findTransactionByFingerprint(fingerprint: String): TransactionEntity? =
        transactionDao().getByFingerprint(fingerprint)

    override suspend fun findUnknownByUniqueKey(key: String): UnknownPaymentEntity? =
        unknownPaymentDao().getByUniqueKey(key)

    override suspend fun findUnknownByFingerprint(fingerprint: String): UnknownPaymentEntity? =
        unknownPaymentDao().getByFingerprint(fingerprint)

    override suspend fun findIgnoredNumber(number: String): Boolean =
        ignoredNumberDao().getByNumber(number) != null

    override suspend fun insertTransaction(transaction: TransactionEntity): Long =
        withTransaction {
            val now = System.currentTimeMillis()
            val toSave = transaction.copy(updatedAt = if (transaction.updatedAt > 0) transaction.updatedAt else now)
            val id = transactionDao().insert(toSave)
            if (id != -1L) {
                val saved = transactionDao().getById(id) ?: toSave.copy(id = id)
                enqueueSyncEvent(
                    entityType = CustomerSyncOutboxEntity.ENTITY_TRANSACTION,
                    entityId = saved.syncId,
                    operation = "upsert",
                    entityVersion = saved.syncVersion,
                    payload = com.amtel.autorecharge.data.repository.CustomerSyncRoomApplier.transactionPayload(saved)
                )
            }
            id
        }

    override suspend fun insertUnknownPayment(payment: UnknownPaymentEntity): Long =
        withTransaction {
            val now = System.currentTimeMillis()
            val toSave = payment.copy(updatedAt = if (payment.updatedAt > 0) payment.updatedAt else now)
            val id = unknownPaymentDao().insert(toSave)
            if (id != -1L) {
                val saved = unknownPaymentDao().getById(id) ?: toSave.copy(id = id)
                enqueueSyncEvent(
                    entityType = CustomerSyncOutboxEntity.ENTITY_UNKNOWN_PAYMENT,
                    entityId = saved.syncId,
                    operation = "upsert",
                    entityVersion = saved.syncVersion,
                    payload = com.amtel.autorecharge.data.repository.CustomerSyncRoomApplier.unknownPaymentPayload(saved)
                )
            }
            id
        }

    private suspend fun enqueueSyncEvent(
        entityType: String,
        entityId: String,
        operation: String,
        entityVersion: Int,
        payload: JSONObject?
    ) {
        customerSyncOutboxDao().coalesceAndInsert(
            CustomerSyncOutboxEntity(
                eventId = UUID.randomUUID().toString(),
                entityId = entityId,
                entityType = entityType,
                operation = operation,
                entityVersion = entityVersion,
                payload = payload?.toString(),
                createdAt = System.currentTimeMillis()
            )
        )
    }

    override suspend fun insertFingerprintClaim(claim: PaymentFingerprintClaimEntity): Long =
        paymentFingerprintClaimDao().insert(claim)

    override suspend fun deleteFingerprintClaim(fingerprint: String) =
        paymentFingerprintClaimDao().delete(fingerprint)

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

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `customers` ADD COLUMN `syncId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `customers` ADD COLUMN `entityVersion` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `customers` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `customers` ADD COLUMN `deletedAt` INTEGER")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `customer_sync_outbox` (
                        `eventId` TEXT NOT NULL,
                        `entityId` TEXT NOT NULL,
                        `operation` TEXT NOT NULL,
                        `entityVersion` INTEGER NOT NULL,
                        `payload` TEXT,
                        `status` TEXT NOT NULL,
                        `attempts` INTEGER NOT NULL,
                        `nextAttemptAt` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`eventId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_sync_outbox_entityId_createdAt` ON `customer_sync_outbox` (`entityId`, `createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_sync_outbox_status_nextAttemptAt` ON `customer_sync_outbox` (`status`, `nextAttemptAt`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `customer_sync_state` (
                        `id` INTEGER NOT NULL,
                        `accountId` TEXT NOT NULL,
                        `deviceId` TEXT NOT NULL,
                        `cursor` INTEGER NOT NULL,
                        `lastSuccessfulSyncAt` INTEGER,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )

                db.query("SELECT id, name, payingNumber, payingNumber2, rechargeNumber, plan, isEnabled, createdAt FROM customers").use { cursor ->
                    while (cursor.moveToNext()) {
                        val localId = cursor.getLong(0)
                        val syncId = UUID.randomUUID().toString()
                        val createdAt = cursor.getLong(7)
                        val payload = JSONObject()
                            .put("name", cursor.getString(1))
                            .put("payingNumber", cursor.getString(2))
                            .put("payingNumber2", if (cursor.isNull(3)) JSONObject.NULL else cursor.getString(3))
                            .put("rechargeNumber", cursor.getString(4))
                            .put("plan", cursor.getString(5))
                            .put("isEnabled", cursor.getInt(6) != 0)
                            .put("createdAt", createdAt)
                        db.execSQL(
                            "UPDATE customers SET syncId = ?, entityVersion = 1, updatedAt = ? WHERE id = ?",
                            arrayOf(syncId, createdAt, localId)
                        )
                        db.execSQL(
                            """
                            INSERT OR IGNORE INTO customer_sync_outbox
                            (eventId, entityId, operation, entityVersion, payload, status, attempts, nextAttemptAt, createdAt)
                            VALUES (?, ?, 'upsert', 1, ?, ?, 0, 0, ?)
                            """.trimIndent(),
                            arrayOf(UUID.randomUUID().toString(), syncId, payload.toString(), CustomerSyncOutboxEntity.PENDING, createdAt)
                        )
                    }
                }
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customers_syncId` ON `customers` (`syncId`)")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `customers` ADD COLUMN `serverSequence` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `sentAt` INTEGER")

                db.query("SELECT eventId, entityId, payload FROM customer_sync_outbox WHERE payload IS NOT NULL").use { cursor ->
                    while (cursor.moveToNext()) {
                        val eventId = cursor.getString(0)
                        val entityId = cursor.getString(1)
                        val payload = JSONObject(cursor.getString(2))
                        if (!payload.has("updatedAt")) {
                            db.query("SELECT updatedAt FROM customers WHERE syncId = ?", arrayOf(entityId)).use { customer ->
                                if (customer.moveToFirst()) {
                                    payload.put("updatedAt", customer.getLong(0))
                                    db.execSQL(
                                        "UPDATE customer_sync_outbox SET payload = ? WHERE eventId = ?",
                                        arrayOf(payload.toString(), eventId)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `payment_fingerprint_claims` (
                        `fingerprint` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`fingerprint`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `payment_fingerprint_claims` (`fingerprint`, `createdAt`)
                    SELECT `fingerprint`, MIN(`timestamp`)
                    FROM `transactions`
                    WHERE `fingerprint` != ''
                    GROUP BY `fingerprint`
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `payment_fingerprint_claims` (`fingerprint`, `createdAt`)
                    SELECT `fingerprint`, MIN(`timestamp`)
                    FROM `unknown_payments`
                    WHERE `fingerprint` != ''
                    GROUP BY `fingerprint`
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val updates = mutableListOf<Pair<Long, String>>()
                db.query(
                    "SELECT id, plan, rechargeNumber, amount, ussdCode FROM transactions"
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(0)
                        val plan = runCatching { PlanType.valueOf(cursor.getString(1)) }.getOrNull()
                            ?: continue
                        val masked = UssdFormatter.maskForDisplay(
                            plan,
                            cursor.getString(2),
                            cursor.getDouble(3),
                            cursor.getString(4)
                        )
                        if (masked != cursor.getString(4)) updates.add(id to masked)
                    }
                }
                updates.forEach { (id, masked) ->
                    db.execSQL(
                        "UPDATE transactions SET ussdCode = ? WHERE id = ?",
                        arrayOf(masked, id)
                    )
                }
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `customer_sync_outbox` ADD COLUMN `entityType` TEXT NOT NULL DEFAULT 'customer'")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `wallet_balances` (
                        `wallet` TEXT NOT NULL,
                        `balance` REAL NOT NULL,
                        `currency` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `source` TEXT NOT NULL,
                        PRIMARY KEY(`wallet`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val uuid = "lower(hex(randomblob(4)) || '-' || hex(randomblob(2)) || '-4' || substr(hex(randomblob(2)),2) || '-' || substr('89ab', abs(random()) % 4 + 1, 1) || substr(hex(randomblob(2)),2) || '-' || hex(randomblob(6)))"

                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `syncId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `syncVersion` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `deletedAt` INTEGER")
                db.execSQL("UPDATE `transactions` SET `syncId` = $uuid WHERE `syncId` = ''")
                db.execSQL("UPDATE `transactions` SET `updatedAt` = CASE WHEN `timestamp` > 0 THEN `timestamp` ELSE `receivedAt` END WHERE `updatedAt` = 0")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_transactions_syncId` ON `transactions` (`syncId`)")

                db.execSQL("ALTER TABLE `unknown_payments` ADD COLUMN `syncId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `unknown_payments` ADD COLUMN `syncVersion` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `unknown_payments` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `unknown_payments` ADD COLUMN `deletedAt` INTEGER")
                db.execSQL("UPDATE `unknown_payments` SET `syncId` = $uuid WHERE `syncId` = ''")
                db.execSQL("UPDATE `unknown_payments` SET `updatedAt` = CASE WHEN `timestamp` > 0 THEN `timestamp` ELSE `receivedAt` END WHERE `updatedAt` = 0")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_unknown_payments_syncId` ON `unknown_payments` (`syncId`)")

                db.execSQL("ALTER TABLE `ignored_numbers` ADD COLUMN `syncId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ignored_numbers` ADD COLUMN `syncVersion` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `ignored_numbers` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `ignored_numbers` ADD COLUMN `deletedAt` INTEGER")
                db.execSQL("UPDATE `ignored_numbers` SET `syncId` = $uuid WHERE `syncId` = ''")
                db.execSQL("UPDATE `ignored_numbers` SET `updatedAt` = `ignoredAt` WHERE `updatedAt` = 0")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_ignored_numbers_syncId` ON `ignored_numbers` (`syncId`)")

                db.execSQL("ALTER TABLE `external_recharges` ADD COLUMN `syncId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `external_recharges` ADD COLUMN `syncVersion` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `external_recharges` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `external_recharges` ADD COLUMN `deletedAt` INTEGER")
                db.execSQL("UPDATE `external_recharges` SET `syncId` = $uuid WHERE `syncId` = ''")
                db.execSQL("UPDATE `external_recharges` SET `updatedAt` = CASE WHEN `timestamp` > 0 THEN `timestamp` ELSE `receivedAt` END WHERE `updatedAt` = 0")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_external_recharges_syncId` ON `external_recharges` (`syncId`)")

                db.execSQL("ALTER TABLE `amtel_sales_events` ADD COLUMN `syncId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `amtel_sales_events` ADD COLUMN `syncVersion` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `amtel_sales_events` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `amtel_sales_events` ADD COLUMN `deletedAt` INTEGER")
                db.execSQL("UPDATE `amtel_sales_events` SET `syncId` = $uuid WHERE `syncId` = ''")
                db.execSQL("UPDATE `amtel_sales_events` SET `updatedAt` = CASE WHEN `timestamp` > 0 THEN `timestamp` ELSE `receivedAt` END WHERE `updatedAt` = 0")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_amtel_sales_events_syncId` ON `amtel_sales_events` (`syncId`)")
            }
        }

        /**
         * Marks synced transactions so startup recovery never treats another phone's
         * in-flight recharge as local USSD work.
         */
        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `remoteApplied` INTEGER NOT NULL DEFAULT 0")
                // Rows written by the sync applier are the only ones stored with the bare
                // "PIN" display placeholder; local rows always carry a formatted masked code.
                // Marking them prevents a pre-update synced recharge from entering USSD recovery.
                db.execSQL("UPDATE `transactions` SET `remoteApplied` = 1 WHERE `ussdCode` = 'PIN'")
            }
        }

        /**
         * Per-customer debt: when > 0, incoming payments reduce the debt instead of
         * triggering an automatic recharge. Default 0 preserves existing behavior.
         */
        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `customers` ADD COLUMN `debtAmount` REAL NOT NULL DEFAULT 0.0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `debt_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `customerId` INTEGER NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `amount` REAL NOT NULL,
                        `balanceBefore` REAL NOT NULL,
                        `balanceAfter` REAL NOT NULL,
                        `type` TEXT NOT NULL,
                        `note` TEXT,
                        `transactionId` INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_debt_events_customerId_timestamp` ON `debt_events` (`customerId`, `timestamp`)")
            }
        }

        /**
         * Adds the two Bulaal Lite exception bundle amounts: $0.25 via Bulaal Zone 1
         * (*918#) and $0.10 via Tanaad Zone 2 (*970#). Existing local bundle edits
         * and enabled/disabled choices are preserved.
         */
        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `bundle_options` (`plan`, `amount`, `label`, `isEnabled`)
                    VALUES
                        ('BULAAL_LITE', 0.25, '10h Unl', 1),
                        ('BULAAL_LITE', 0.1, '700MB', 1)
                    """.trimIndent()
                )
            }
        }

        /**
         * Marks which older debt event a reversal undoes, so one event cannot be reversed twice.
         */
        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `debt_events` ADD COLUMN `reversedEventId` INTEGER")
            }
        }

        /**
         * Adds sync identity and version columns to `debt_events` so debt history can be
         * synchronized across devices.
         */
        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val uuid = "lower(hex(randomblob(4)) || '-' || hex(randomblob(2)) || '-4' || substr(hex(randomblob(2)),2) || '-' || substr('89ab', abs(random()) % 4 + 1, 1) || substr(hex(randomblob(2)),2) || '-' || hex(randomblob(6)))"
                db.execSQL("ALTER TABLE `debt_events` ADD COLUMN `syncId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `debt_events` ADD COLUMN `syncVersion` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `debt_events` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `debt_events` ADD COLUMN `deletedAt` INTEGER")
                db.execSQL("UPDATE `debt_events` SET `syncId` = $uuid WHERE `syncId` = ''")
                db.execSQL("UPDATE `debt_events` SET `updatedAt` = `timestamp` WHERE `updatedAt` = 0")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_debt_events_syncId` ON `debt_events` (`syncId`)")
            }
        }

        val ALL_MIGRATIONS = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
            MIGRATION_12_13,
            MIGRATION_13_14,
            MIGRATION_14_15,
            MIGRATION_15_16,
            MIGRATION_16_17,
            MIGRATION_17_18
        )
    }
}
