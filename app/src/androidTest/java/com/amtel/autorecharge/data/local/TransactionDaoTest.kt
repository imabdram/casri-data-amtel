package com.amtel.autorecharge.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.TransactionStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TransactionDaoTest {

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
    fun recentManualRechargeMatchesCustomerOrPaymentNumberOnly() = runBlocking {
        val now = System.currentTimeMillis()
        database.transactionDao().insert(transaction(
            uniqueKey = "recent-manual",
            provider = "MANUAL",
            customerId = 12,
            payingNumber = "717000111",
            timestamp = now,
            status = TransactionStatus.CONFIRMED
        ))
        database.transactionDao().insert(transaction(
            uniqueKey = "recent-automatic",
            provider = "MYCASH",
            customerId = 13,
            payingNumber = "717000222",
            timestamp = now,
            status = TransactionStatus.CONFIRMED
        ))

        assertNotNull(
            database.transactionDao().findRecentManualRecharge(
                customerId = 12,
                payingNumber = "717000333",
                since = now - 60_000
            )
        )
        assertNull(
            database.transactionDao().findRecentManualRecharge(
                customerId = 99,
                payingNumber = "717000222",
                since = now - 60_000
            )
        )
    }

    private fun transaction(
        uniqueKey: String,
        provider: String,
        customerId: Long,
        payingNumber: String,
        timestamp: Long,
        status: TransactionStatus
    ) = TransactionEntity(
        uniqueKey = uniqueKey,
        provider = provider,
        customerId = customerId,
        customerName = "Test",
        payingNumber = payingNumber,
        rechargeNumber = "710000001",
        amount = 0.5,
        plan = PlanType.BULAAL,
        ussdCode = "*918*710000001*0.5#",
        status = status,
        rawSms = "",
        timestamp = timestamp
    )
}
