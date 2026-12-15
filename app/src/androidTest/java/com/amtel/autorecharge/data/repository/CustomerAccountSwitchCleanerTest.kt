package com.amtel.autorecharge.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.amtel.autorecharge.data.local.AppDatabase
import com.amtel.autorecharge.data.local.entity.AmtelSalesEventEntity
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity
import com.amtel.autorecharge.data.local.entity.CustomerSyncStateEntity
import com.amtel.autorecharge.data.local.entity.ExternalRechargeEntity
import com.amtel.autorecharge.data.local.entity.IgnoredNumberEntity
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.TransactionStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CustomerAccountSwitchCleanerTest {
    private lateinit var database: AppDatabase
    private lateinit var cleaner: CustomerAccountSwitchCleaner

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        cleaner = CustomerAccountSwitchCleaner(database)
        runBlocking {
            database.customerSyncStateDao().save(
                CustomerSyncStateEntity(accountId = "old-account", deviceId = "old-device")
            )
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun confirmedSwitchClearsLocalBusinessDataAndReplacesSyncOwner() = runBlocking {
        val customer = CustomerEntity(
            name = "Synthetic",
            payingNumber = "252710000001",
            rechargeNumber = "252710000002",
            plan = PlanType.BULAAL
        )
        database.customerDao().insert(customer)
        database.customerSyncOutboxDao().insertIfAbsent(
            CustomerSyncOutboxEntity(
                eventId = "old-event",
                entityId = customer.syncId,
                operation = "upsert",
                entityVersion = 1,
                payload = "{}",
                createdAt = 1
            )
        )
        database.transactionDao().insert(transaction(TransactionStatus.CONFIRMED))
        database.unknownPaymentDao().insert(
            UnknownPaymentEntity(
                uniqueKey = "unknown-key",
                provider = "synthetic",
                senderName = "Synthetic",
                payingNumber = "252710000003",
                amount = 0.2,
                rawSms = "synthetic"
            )
        )
        database.ignoredNumberDao().insert(IgnoredNumberEntity("252710000004", "Synthetic"))
        database.externalRechargeDao().insert(
            ExternalRechargeEntity(
                confirmationRef = "external-ref",
                rechargeNumber = "252710000002",
                amount = 0.2,
                newEvcBalance = 1.0
            )
        )
        database.amtelSalesEventDao().insert(
            AmtelSalesEventEntity(eventRef = "sale-ref", amount = 0.2, timestamp = 1)
        )

        cleaner.clearForAccountSwitch("new-account", "new-device")

        assertEquals(0, database.customerDao().count())
        assertEquals(0, database.customerSyncOutboxDao().count())
        assertEquals(0, database.transactionDao().getAll().first().size)
        assertEquals(0, database.unknownPaymentDao().getActive().first().size)
        assertEquals(0, database.ignoredNumberDao().getAll().first().size)
        assertEquals(0.0, database.amtelSalesEventDao().observeTodaySales(0).first(), 0.0)
        assertNull(database.externalRechargeDao().findLatestByNumberAndAmount("252710000002", 0.2))
        assertEquals("new-account", database.customerSyncStateDao().get()?.accountId)
        assertEquals("new-device", database.customerSyncStateDao().get()?.deviceId)
        assertEquals(0L, database.customerSyncStateDao().get()?.cursor ?: -1L)
    }

    @Test
    fun accountSwitchWaitsForPendingRechargeStates() = runBlocking {
        val customer = CustomerEntity(
            name = "Keep local",
            payingNumber = "252710000001",
            rechargeNumber = "252710000002",
            plan = PlanType.BULAAL
        )
        database.customerDao().insert(customer)

        listOf(TransactionStatus.QUEUED, TransactionStatus.SENDING, TransactionStatus.SENT)
            .forEach { status ->
                database.transactionDao().insert(transaction(status))
                assertThrows(IllegalStateException::class.java) {
                    runBlocking { cleaner.clearForAccountSwitch("new-account", "new-device") }
                }
                database.transactionDao().deleteAll()
            }

        assertEquals(1, database.customerDao().count())
        assertEquals("old-account", database.customerSyncStateDao().get()?.accountId)
    }

    private fun transaction(status: TransactionStatus) = TransactionEntity(
        uniqueKey = "transaction-${status.name}",
        provider = "MANUAL",
        customerName = "Synthetic",
        payingNumber = "252710000001",
        rechargeNumber = "252710000002",
        amount = 0.2,
        plan = PlanType.BULAAL,
        ussdCode = "*918*252710000002*20#",
        status = status,
        rawSms = "synthetic"
    )
}
