package com.amtel.autorecharge.data.local

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

/**
 * Instrumented migration test scaffold.
 *
 * The latest schema migration is covered explicitly below. Add a matching
 * test whenever a future Room schema version is introduced.
 *
 * Requires an emulator or device: `./gradlew connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val TEST_DB = "migration-test"

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    @Throws(IOException::class)
    fun databaseBuildsAtLatestVersion() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.databaseBuilder(context, AppDatabase::class.java, TEST_DB).build()
        assertNotNull(db.openHelper.readableDatabase)
        db.close()
        context.deleteDatabase(TEST_DB)
    }

    @Test
    @Throws(IOException::class)
    fun migratesVersion4To5() {
        helper.createDatabase(TEST_DB, 4).close()
        helper.runMigrationsAndValidate(TEST_DB, 5, true, AppDatabase.MIGRATION_4_5)
    }

    @Test
    @Throws(IOException::class)
    fun migratesVersion5To6() {
        helper.createDatabase(TEST_DB, 5).close()
        helper.runMigrationsAndValidate(TEST_DB, 6, true, AppDatabase.MIGRATION_5_6)
    }

    @Test
    @Throws(IOException::class)
    fun migratesVersion6To7AndBackfillsCustomersOnce() {
        helper.createDatabase(TEST_DB, 6).apply {
            execSQL(
                """
                INSERT INTO customers
                    (name, payingNumber, payingNumber2, rechargeNumber, plan, isEnabled, createdAt)
                VALUES ('Synthetic', '252710000001', NULL, '252710000002', 'BULAAL', 1, 1700000000000)
                """.trimIndent()
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            TEST_DB,
            7,
            true,
            AppDatabase.MIGRATION_6_7
        )
        migrated.query("SELECT syncId, entityVersion, updatedAt FROM customers").use { customer ->
            assertTrue(customer.moveToFirst())
            assertTrue(customer.getString(0).isNotBlank())
            assertEquals(1, customer.getInt(1))
            assertEquals(1_700_000_000_000L, customer.getLong(2))
        }
        migrated.query(
            "SELECT entityId, operation, entityVersion, payload FROM customer_sync_outbox"
        ).use { outbox ->
            assertTrue(outbox.moveToFirst())
            assertEquals("upsert", outbox.getString(1))
            assertEquals(1, outbox.getInt(2))
            assertTrue(outbox.getString(3).contains("Synthetic"))
            assertTrue(outbox.getString(0).isNotBlank())
            assertEquals(1, outbox.count)
        }
        migrated.close()
    }

    @Test
    @Throws(IOException::class)
    fun migratesVersion7To8AndAddsCustomerAndTransactionRecoveryFields() {
        helper.createDatabase(TEST_DB, 7).close()
        val migrated = helper.runMigrationsAndValidate(
            TEST_DB,
            8,
            true,
            AppDatabase.MIGRATION_7_8
        )
        migrated.query("SELECT serverSequence FROM customers LIMIT 0").close()
        migrated.query("SELECT sentAt FROM transactions LIMIT 0").close()
        migrated.close()
    }

    @Test
    @Throws(IOException::class)
    fun migratesVersion8To9AndBackfillsFingerprintClaimsWithoutChangingRows() {
        helper.createDatabase(TEST_DB, 8).apply {
            execSQL(
                """
                INSERT INTO transactions
                    (uniqueKey, provider, customerName, payingNumber, rechargeNumber, amount, plan,
                     ussdCode, status, rawSms, timestamp, receivedAt, fingerprint)
                VALUES
                    ('tx-1', 'MYCASH', 'Test', '710000001', '710000002', 0.5, 'BULAAL',
                     '*918*710000002*0.5#', 'QUEUED', '', 1000, 1000, 'fp-dup'),
                    ('tx-2', 'MYCASH', 'Test', '710000003', '710000004', 0.5, 'BULAAL',
                     '*918*710000004*0.5#', 'QUEUED', '', 2000, 2000, 'fp-dup'),
                    ('tx-3', 'MYCASH', 'Test', '710000005', '710000006', 0.5, 'BULAAL',
                     '*918*710000006*0.5#', 'QUEUED', '', 3000, 3000, 'fp-tx'),
                    ('tx-4', 'MANUAL', 'Test', '710000007', '710000008', 0.5, 'BULAAL',
                     '*918*710000008*0.5#', 'QUEUED', '', 4000, 4000, '')
                """.trimIndent()
            )
            execSQL(
                """
                INSERT INTO unknown_payments
                    (uniqueKey, provider, senderName, payingNumber, amount, rawSms, timestamp,
                     receivedAt, fingerprint)
                VALUES
                    ('unknown-1', 'MYCASH', 'Sender', '710000009', 0.5, '', 1000, 1000, 'fp-dup'),
                    ('unknown-2', 'MYCASH', 'Sender', '710000010', 0.5, '', 2000, 2000, 'fp-unknown'),
                    ('unknown-3', 'MYCASH', 'Sender', '710000011', 0.5, '', 3000, 3000, '')
                """.trimIndent()
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            TEST_DB,
            9,
            true,
            AppDatabase.MIGRATION_8_9
        )
        migrated.query("SELECT COUNT(*) FROM transactions").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(4, cursor.getInt(0))
        }
        migrated.query("SELECT COUNT(*) FROM unknown_payments").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(3, cursor.getInt(0))
        }
        migrated.query(
            "SELECT fingerprint, createdAt FROM payment_fingerprint_claims ORDER BY fingerprint"
        ).use { cursor ->
            assertEquals(3, cursor.count)
            assertTrue(cursor.moveToFirst())
            assertEquals("fp-dup", cursor.getString(0))
            assertEquals(1000L, cursor.getLong(1))
            assertTrue(cursor.moveToNext())
            assertEquals("fp-tx", cursor.getString(0))
            assertTrue(cursor.moveToNext())
            assertEquals("fp-unknown", cursor.getString(0))
        }
        migrated.close()
    }

    @Test
    @Throws(IOException::class)
    fun migratesVersion9To10AndMasksStoredUssdPins() {
        helper.createDatabase(TEST_DB, 9).apply {
            execSQL(
                """
                INSERT INTO transactions
                    (uniqueKey, provider, customerName, payingNumber, rechargeNumber, amount, plan,
                     ussdCode, status, rawSms, timestamp, receivedAt, fingerprint)
                VALUES
                    ('legacy-pin', 'MANUAL', 'Test', '710000001', '710000002', 2.5, 'BULAAL',
                     '*918*710000002*2*5*1234#', 'FAILED', '', 1000, 1000, ''),
                    ('legacy-no-pin', 'MANUAL', 'Test', '710000003', '710000004', 1.0, 'TANAAD_ZONE_2',
                     '*970*710000004*1#', 'FAILED', '', 2000, 2000, '')
                """.trimIndent()
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            TEST_DB,
            10,
            true,
            AppDatabase.MIGRATION_9_10
        )
        migrated.query(
            "SELECT ussdCode FROM transactions WHERE uniqueKey = 'legacy-pin'"
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("*918*710000002*2*5*PIN#", cursor.getString(0))
        }
        migrated.query(
            "SELECT ussdCode FROM transactions WHERE uniqueKey = 'legacy-no-pin'"
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("*970*710000004*1#", cursor.getString(0))
        }
        migrated.close()
    }

    @Test
    @Throws(IOException::class)
    fun migratesVersion10To11AndAddsWalletBalances() {
        helper.createDatabase(TEST_DB, 10).close()
        val migrated = helper.runMigrationsAndValidate(
            TEST_DB,
            11,
            true,
            AppDatabase.MIGRATION_10_11
        )
        migrated.query(
            "SELECT wallet, balance, currency, updatedAt, source FROM wallet_balances LIMIT 0"
        ).close()
        migrated.close()
    }

    @Test
    @Throws(IOException::class)
    fun migratesVersion12To13AndBackfillsStableSyncIds() {
        helper.createDatabase(TEST_DB, 12).apply {
            execSQL(
                """
                INSERT INTO transactions
                    (uniqueKey, provider, customerName, payingNumber, rechargeNumber, amount, plan,
                     ussdCode, status, rawSms, timestamp, receivedAt, fingerprint)
                VALUES
                    ('tx-sync-1', 'SAHAL', 'Test', '710000001', '710000002', 1.0, 'BULAAL',
                     '*918*710000002*1#', 'QUEUED', '', 1000, 1000, 'fp-1')
                """.trimIndent()
            )
            execSQL(
                """
                INSERT INTO ignored_numbers (normalizedNumber, senderName, ignoredAt)
                VALUES ('710000003', 'Spam', 2000)
                """.trimIndent()
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            TEST_DB,
            13,
            true,
            AppDatabase.MIGRATION_12_13
        )
        listOf(
            "transactions" to 1000L,
            "ignored_numbers" to 2000L,
            "unknown_payments" to null,
            "external_recharges" to null,
            "amtel_sales_events" to null
        ).forEach { (table, expectedUpdatedAt) ->
            migrated.query("SELECT syncId, syncVersion, updatedAt FROM $table").use { cursor ->
                while (cursor.moveToNext()) {
                    assertTrue(cursor.getString(0).isNotBlank())
                    assertEquals(1, cursor.getInt(1))
                    if (expectedUpdatedAt != null) assertEquals(expectedUpdatedAt, cursor.getLong(2))
                }
            }
        }
        migrated.query("SELECT COUNT(DISTINCT syncId) = COUNT(*) FROM transactions").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
        }
        migrated.close()
    }

    @Test
    @Throws(IOException::class)
    fun migratesVersion13To14WithLocalRecoveryDefault() {
        helper.createDatabase(TEST_DB, 13).apply {
            execSQL(
                """
                INSERT INTO transactions
                    (uniqueKey, provider, customerName, payingNumber, rechargeNumber, amount, plan,
                     ussdCode, status, rawSms, timestamp, receivedAt, fingerprint, syncId, syncVersion, updatedAt)
                VALUES
                    ('tx-remote-1', 'SAHAL', 'Test', '710000001', '710000002', 1.0, 'BULAAL',
                     'PIN', 'QUEUED', '', 1000, 1000, 'fp-remote-1', '11111111-1111-4111-8111-111111111111', 1, 1000),
                    ('tx-local-1', 'SAHAL', 'Test', '710000001', '710000002', 1.0, 'BULAAL',
                     '*918*710000002*1*PIN#', 'QUEUED', '', 1000, 1000, 'fp-local-1', '22222222-2222-4222-8222-222222222222', 1, 1000)
                """.trimIndent()
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            TEST_DB,
            14,
            true,
            AppDatabase.MIGRATION_13_14
        )
        migrated.query("SELECT uniqueKey, remoteApplied FROM transactions ORDER BY uniqueKey").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("tx-local-1", cursor.getString(0))
            assertEquals(0, cursor.getInt(1))
            assertTrue(cursor.moveToNext())
            // A pre-update synced row is identified by the bare placeholder and marked remote.
            assertEquals("tx-remote-1", cursor.getString(0))
            assertEquals(1, cursor.getInt(1))
        }
        migrated.close()
    }

    @Test
    @Throws(IOException::class)
    fun migratesVersion15To16WithBulaalLiteExceptionBundles() {
        helper.createDatabase(TEST_DB, 15).apply {
            execSQL(
                """
                INSERT INTO bundle_options
                    (plan, amount, label, isEnabled)
                VALUES
                    ('BULAAL_LITE', 0.5, '60h Unl', 1),
                    ('BULAAL_LITE', 2.0, 'Weekly Unl', 0)
                """.trimIndent()
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            TEST_DB,
            16,
            true,
            AppDatabase.MIGRATION_15_16
        )
        migrated.query(
            "SELECT plan, amount, label, isEnabled FROM bundle_options ORDER BY amount"
        ).use { cursor ->
            val rows = mutableListOf<String>()
            while (cursor.moveToNext()) {
                rows += "${cursor.getString(0)}|${cursor.getDouble(1)}|${cursor.getString(2)}|${cursor.getInt(3)}"
            }
            assertEquals(
                listOf(
                    "BULAAL_LITE|0.1|700MB|1",
                    "BULAAL_LITE|0.25|10h Unl|1",
                    "BULAAL_LITE|0.5|60h Unl|1",
                    "BULAAL_LITE|2.0|Weekly Unl|0"
                ),
                rows
            )
        }
        migrated.close()
    }

    @Test
    @Throws(IOException::class)
    fun migratesVersion16To17WithDebtReversalColumn() {
        helper.createDatabase(TEST_DB, 16).apply {
            execSQL(
                """
                INSERT INTO debt_events
                    (customerId, timestamp, amount, balanceBefore, balanceAfter, type, note, transactionId)
                VALUES
                    (7, 1700000000000, 2.0, 5.0, 3.0, 'PAYMENT_APPLIED', 'old event', 11)
                """.trimIndent()
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            TEST_DB,
            17,
            true,
            AppDatabase.MIGRATION_16_17
        )
        migrated.query(
            "SELECT type, balanceBefore, balanceAfter, reversedEventId FROM debt_events"
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("PAYMENT_APPLIED", cursor.getString(0))
            assertEquals(5.0, cursor.getDouble(1), 0.0001)
            assertEquals(3.0, cursor.getDouble(2), 0.0001)
            assertTrue(cursor.isNull(3))
        }
        migrated.close()
    }
}
