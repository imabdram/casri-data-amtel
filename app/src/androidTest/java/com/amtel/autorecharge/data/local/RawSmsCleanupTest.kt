package com.amtel.autorecharge.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.TransactionStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RawSmsCleanupTest {

    private lateinit var database: AppDatabase

    @Before
    fun createDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun oldRawSmsIsClearedAndRowsAndStructuredFieldsRemain() = runBlocking {
        val now = 2_000_000_000_000L
        val oldReceivedAt = now - RAW_SMS_RETENTION_MS - 1
        database.transactionDao().insert(transaction("old-tx", oldReceivedAt, "old transaction sms"))
        database.unknownPaymentDao().insert(unknown("old-unknown", oldReceivedAt, "old unknown sms"))

        clearExpiredRawSms(database, now)

        val transactions = database.transactionDao().getAll().first()
        assertEquals(1, transactions.size)
        val transaction = transactions.single()
        assertEquals("", transaction.rawSms)
        assertEquals("old-tx", transaction.uniqueKey)
        assertEquals(0.5, transaction.amount, 0.0)
        assertEquals(TransactionStatus.QUEUED, transaction.status)
        assertEquals(oldReceivedAt, transaction.receivedAt)

        val unknownPayments = database.unknownPaymentDao().getActive().first()
        assertEquals(1, unknownPayments.size)
        val unknownPayment = unknownPayments.single()
        assertEquals("", unknownPayment.rawSms)
        assertEquals("old-unknown", unknownPayment.uniqueKey)
        assertEquals(0.5, unknownPayment.amount, 0.0)
        assertEquals(oldReceivedAt, unknownPayment.receivedAt)
    }

    @Test
    fun recentRawSmsIsUntouched() = runBlocking {
        val now = 2_000_000_000_000L
        val recentReceivedAt = now - RAW_SMS_RETENTION_MS + 1
        database.transactionDao().insert(transaction("recent-tx", recentReceivedAt, "recent transaction sms"))
        database.unknownPaymentDao().insert(unknown("recent-unknown", recentReceivedAt, "recent unknown sms"))

        clearExpiredRawSms(database, now)

        assertEquals("recent transaction sms", database.transactionDao().getAll().first().single().rawSms)
        assertEquals("recent unknown sms", database.unknownPaymentDao().getActive().first().single().rawSms)
    }

    @Test
    fun cleanupIsIdempotent() = runBlocking {
        val now = 2_000_000_000_000L
        val oldReceivedAt = now - RAW_SMS_RETENTION_MS - 1
        database.transactionDao().insert(transaction("old-tx", oldReceivedAt, "old transaction sms"))
        database.unknownPaymentDao().insert(unknown("old-unknown", oldReceivedAt, "old unknown sms"))

        clearExpiredRawSms(database, now)
        clearExpiredRawSms(database, now)

        val transaction = database.transactionDao().getAll().first().single()
        val unknownPayment = database.unknownPaymentDao().getActive().first().single()
        assertEquals("", transaction.rawSms)
        assertEquals("", unknownPayment.rawSms)
        assertEquals(oldReceivedAt, transaction.receivedAt)
        assertEquals(oldReceivedAt, unknownPayment.receivedAt)
    }

    @Test
    fun blankRawSmsIsHandledSafely() = runBlocking {
        val now = 2_000_000_000_000L
        val oldReceivedAt = now - RAW_SMS_RETENTION_MS - 1
        database.transactionDao().insert(transaction("blank-tx", oldReceivedAt, ""))
        database.unknownPaymentDao().insert(unknown("blank-unknown", oldReceivedAt, ""))

        clearExpiredRawSms(database, now)

        val transactions = database.transactionDao().getAll().first()
        val unknownPayments = database.unknownPaymentDao().getActive().first()
        assertEquals(1, transactions.size)
        assertEquals(1, unknownPayments.size)
        assertEquals("", transactions.single().rawSms)
        assertEquals("", unknownPayments.single().rawSms)
    }

    private fun transaction(
        uniqueKey: String,
        receivedAt: Long,
        rawSms: String
    ) = TransactionEntity(
        uniqueKey = uniqueKey,
        provider = "MYCASH",
        customerName = "Test",
        payingNumber = "717000111",
        rechargeNumber = "710000001",
        amount = 0.5,
        plan = PlanType.BULAAL,
        ussdCode = "*918*710000001*0.5#",
        status = TransactionStatus.QUEUED,
        rawSms = rawSms,
        timestamp = receivedAt,
        receivedAt = receivedAt
    )

    private fun unknown(
        uniqueKey: String,
        receivedAt: Long,
        rawSms: String
    ) = UnknownPaymentEntity(
        uniqueKey = uniqueKey,
        provider = "MYCASH",
        senderName = "Test",
        payingNumber = "717000222",
        amount = 0.5,
        rawSms = rawSms,
        timestamp = receivedAt,
        receivedAt = receivedAt
    )
}
