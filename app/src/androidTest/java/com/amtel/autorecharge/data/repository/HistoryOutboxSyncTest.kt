package com.amtel.autorecharge.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.amtel.autorecharge.data.local.AppDatabase
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.TransactionStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * History mutations must commit the row and its sanitized outbox event together, with a
 * monotonically increasing version. Synthetic data only; no SMS/USSD/recharge is performed.
 */
@RunWith(AndroidJUnit4::class)
class HistoryOutboxSyncTest {
    private lateinit var database: AppDatabase
    private lateinit var transactions: TransactionRepositoryImpl
    private lateinit var unknownPayments: UnknownPaymentRepositoryImpl

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        transactions = TransactionRepositoryImpl(
            database,
            database.transactionDao(),
            database.customerSyncOutboxDao()
        )
        unknownPayments = UnknownPaymentRepositoryImpl(
            database,
            database.unknownPaymentDao(),
            database.customerSyncOutboxDao()
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun transaction() = TransactionEntity(
        uniqueKey = "SAHAL-SYNTHETIC-1",
        provider = "SAHAL",
        customerName = "Synthetic Customer",
        payingNumber = "252710000001",
        rechargeNumber = "252710000002",
        amount = 2.5,
        plan = PlanType.BULAAL,
        ussdCode = "*918*252710000002*2*5*PIN#",
        status = TransactionStatus.QUEUED,
        rawSms = "synthetic sms body",
        timestamp = 1_000,
        receivedAt = 1_000,
        fingerprint = "fp-synthetic-1",
        updatedAt = 1_000
    )

    private fun unknownPayment() = UnknownPaymentEntity(
        uniqueKey = "MYCASH-SYNTHETIC-1",
        provider = "MYCASH",
        senderName = "Synthetic Sender",
        payingNumber = "252710000003",
        amount = 1.0,
        rawSms = "synthetic sms body",
        timestamp = 1_000,
        receivedAt = 1_000,
        fingerprint = "fp-synthetic-2",
        updatedAt = 1_000
    )

    @Test
    fun transactionInsertAndStatusChangesQueueMonotonicVersions() = runBlocking {
        val id = transactions.insert(transaction())
        val outbox = database.customerSyncOutboxDao()
        val first = outbox.getReady(Long.MAX_VALUE, Int.MAX_VALUE).single()
        val saved = checkNotNull(database.transactionDao().getById(id))
        assertEquals(saved.syncId, first.entityId)
        assertEquals(saved.syncVersion, first.entityVersion)

        transactions.updateStatus(id, TransactionStatus.SENT)
        val afterSent = outbox.getReady(Long.MAX_VALUE, Int.MAX_VALUE).single()
        transactions.confirm(id, "REF-SYNTHETIC")
        val afterConfirm = outbox.getReady(Long.MAX_VALUE, Int.MAX_VALUE).single()

        // Older snapshots are coalesced; the remaining event is always the newest version.
        assertTrue(first.entityVersion < afterSent.entityVersion)
        assertTrue(afterSent.entityVersion < afterConfirm.entityVersion)
        assertEquals(saved.syncId, afterConfirm.entityId)
    }

    @Test
    fun unknownPaymentInsertDismissAndDeleteCoalesceToTombstone() = runBlocking {
        val outbox = database.customerSyncOutboxDao()
        val id = unknownPayments.insert(unknownPayment())
        val afterInsert = outbox.getReady(Long.MAX_VALUE, Int.MAX_VALUE).single()
        unknownPayments.dismiss(id)
        val afterDismiss = outbox.getReady(Long.MAX_VALUE, Int.MAX_VALUE).single()
        unknownPayments.delete(id)
        val afterDelete = outbox.getReady(Long.MAX_VALUE, Int.MAX_VALUE).single()

        assertTrue(afterInsert.entityVersion < afterDismiss.entityVersion)
        assertTrue(afterDismiss.entityVersion < afterDelete.entityVersion)
        val lastPayload = JSONObject(checkNotNull(afterDelete.payload))
        assertEquals(true, lastPayload.getBoolean("deleted"))
        assertEquals(false, lastPayload.has("rawSms"))
    }

    @Test
    fun duplicateInsertDoesNotQueueASecondEvent() = runBlocking {
        transactions.insert(transaction())
        val duplicateId = transactions.insert(transaction())

        assertEquals(-1L, duplicateId)
        assertEquals(1, database.customerSyncOutboxDao().count())
    }

    @Test
    fun rawSmsCleanupKeepsStructuredHistory() = runBlocking {
        transactions.insert(transaction())
        unknownPayments.insert(unknownPayment())

        database.transactionDao().clearRawSmsBefore(cutoff = 2_000)
        database.unknownPaymentDao().clearRawSmsBefore(cutoff = 2_000)

        val transaction = checkNotNull(database.transactionDao().getAll().first().single())
        val payment = checkNotNull(database.unknownPaymentDao().getById(1))
        assertEquals("", transaction.rawSms)
        assertEquals("", payment.rawSms)
        assertTrue(transaction.amount > 0)
        assertTrue(payment.amount > 0)
    }
}
