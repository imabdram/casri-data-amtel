package com.amtel.autorecharge.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.amtel.autorecharge.data.local.entity.PaymentFingerprintClaimEntity
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.TransactionStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PaymentFingerprintClaimTest {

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
    fun duplicateFingerprintWithinTransactionsIsRejected() = runBlocking {
        assertTrue(insertTransactionIfNew("tx-1", "fp-shared") > 0)

        assertEquals(-1L, insertTransactionIfNew("tx-2", "fp-shared"))
        assertEquals(1, database.transactionDao().getAll().first().size)
    }

    @Test
    fun duplicateFingerprintAcrossTransactionAndUnknownPaymentIsRejected() = runBlocking {
        assertTrue(insertTransactionIfNew("tx-1", "fp-shared") > 0)

        assertEquals(-1L, insertUnknownIfNew("unknown-1", "fp-shared"))
        assertEquals(1, database.transactionDao().getAll().first().size)
        assertEquals(0, database.unknownPaymentDao().getActive().first().size)
    }

    @Test
    fun emptyFingerprintsCanBeInsertedMultipleTimes() = runBlocking {
        assertTrue(insertTransactionIfNew("tx-1", "") > 0)
        assertTrue(insertTransactionIfNew("tx-2", "") > 0)
        assertTrue(insertUnknownIfNew("unknown-1", "") > 0)
        assertTrue(insertUnknownIfNew("unknown-2", "") > 0)

        assertEquals(2, database.transactionDao().getAll().first().size)
        assertEquals(2, database.unknownPaymentDao().getActive().first().size)
    }

    @Test
    fun retryingTheSameFingerprintDoesNotCreateAnotherRow() = runBlocking {
        assertTrue(insertTransactionIfNew("tx-1", "fp-retry") > 0)

        assertEquals(-1L, insertTransactionIfNew("tx-1", "fp-retry"))
        assertEquals(-1L, insertUnknownIfNew("unknown-retry", "fp-retry"))
        assertEquals(1, database.transactionDao().getAll().first().size)
        assertEquals(0, database.unknownPaymentDao().getActive().first().size)
    }

    private suspend fun insertTransactionIfNew(uniqueKey: String, fingerprint: String): Long {
        if (!claimFingerprint(fingerprint)) return -1L
        val id = database.transactionDao().insert(
            TransactionEntity(
                uniqueKey = uniqueKey,
                provider = "MYCASH",
                customerName = "Test",
                payingNumber = "717000111",
                rechargeNumber = "710000001",
                amount = 0.5,
                plan = PlanType.BULAAL,
                ussdCode = "*918*710000001*0.5#",
                status = TransactionStatus.QUEUED,
                rawSms = "",
                fingerprint = fingerprint
            )
        )
        if (id == -1L) releaseFingerprintClaim(fingerprint)
        return id
    }

    private suspend fun insertUnknownIfNew(uniqueKey: String, fingerprint: String): Long {
        if (!claimFingerprint(fingerprint)) return -1L
        val id = database.unknownPaymentDao().insert(
            UnknownPaymentEntity(
                uniqueKey = uniqueKey,
                provider = "MYCASH",
                senderName = "Sender",
                payingNumber = "717000222",
                amount = 0.5,
                rawSms = "",
                fingerprint = fingerprint
            )
        )
        if (id == -1L) releaseFingerprintClaim(fingerprint)
        return id
    }

    private suspend fun claimFingerprint(fingerprint: String): Boolean {
        if (fingerprint.isBlank()) return true
        return database.paymentFingerprintClaimDao().insert(
            PaymentFingerprintClaimEntity(
                fingerprint = fingerprint,
                createdAt = System.currentTimeMillis()
            )
        ) != -1L
    }

    private suspend fun releaseFingerprintClaim(fingerprint: String) {
        if (fingerprint.isBlank()) return
        database.paymentFingerprintClaimDao().delete(fingerprint)
    }
}
