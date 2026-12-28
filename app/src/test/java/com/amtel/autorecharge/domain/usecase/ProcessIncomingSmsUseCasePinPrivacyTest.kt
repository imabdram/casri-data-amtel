package com.amtel.autorecharge.domain.usecase

import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.domain.model.ParsedSms
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.testing.FakeAmtelSalesEventRepository
import com.amtel.autorecharge.testing.FakeBundleRepository
import com.amtel.autorecharge.testing.FakeCustomerRepository
import com.amtel.autorecharge.testing.FakeExternalRechargeRepository
import com.amtel.autorecharge.testing.FakeIgnoredNumberRepository
import com.amtel.autorecharge.testing.FakeIncomingSmsDatabaseOps
import com.amtel.autorecharge.testing.FakeRechargeQueue
import com.amtel.autorecharge.testing.FakeRechargeSettings
import com.amtel.autorecharge.testing.FakeSmsNotifier
import com.amtel.autorecharge.testing.FakeTransactionRepository
import com.amtel.autorecharge.testing.FakeUnknownPaymentRepository
import com.amtel.autorecharge.testing.FakeWalletBalanceRepository
import com.amtel.autorecharge.testing.SYNTHETIC_PIN
import com.amtel.autorecharge.testing.allFieldValues
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProcessIncomingSmsUseCasePinPrivacyTest {

    @Test
    fun `queued payment transaction never stores or queues the raw pin`() = runTest {
        val customer = CustomerEntity(
            id = 11L,
            name = "Test Customer",
            payingNumber = "0711111111",
            rechargeNumber = "717277574",
            plan = PlanType.BULAAL
        )
        val database = FakeIncomingSmsDatabaseOps()
        val repository = FakeTransactionRepository()
        val queue = FakeRechargeQueue()
        val notifier = FakeSmsNotifier()
        val settings = FakeRechargeSettings(pin = SYNTHETIC_PIN)
        val payment = ParsedSms.Payment(
            provider = "SAHAL",
            senderName = "SAHAL",
            payingNumber = customer.payingNumber,
            amount = 2.5,
            rawSms = "Payment received for test bundle",
            uniqueKey = "SAHAL-TEST-1",
            timestamp = 1_700_000_000_000L,
            fingerprint = "fp-test-1"
        )

        ProcessIncomingSmsUseCase(
            database = database,
            customerRepository = FakeCustomerRepository(customer),
            transactionRepository = repository,
            externalRechargeRepository = FakeExternalRechargeRepository(),
            amtelSalesEventRepository = FakeAmtelSalesEventRepository(),
            unknownPaymentRepository = FakeUnknownPaymentRepository(),
            ignoredNumberRepository = FakeIgnoredNumberRepository(),
            bundleRepository = FakeBundleRepository(),
            settings = settings,
            ussdQueueManager = queue,
            notificationHelper = notifier,
            walletBalanceRepository = FakeWalletBalanceRepository(),
            debtRepository = com.amtel.autorecharge.testing.FakeDebtRepository()
        )(payment)

        val stored = database.transactions.single()
        assertEquals(TransactionStatus.QUEUED, stored.status)
        assertEquals("*918*717277574*2*5*PIN#", stored.ussdCode)
        assertFalse(stored.ussdCode.contains(SYNTHETIC_PIN))
        assertFalse(stored.allFieldValues().contains(SYNTHETIC_PIN))

        val queued = queue.requests.single()
        assertEquals(stored.id, queued.transactionId)
        assertEquals("*918*717277574*2*5*PIN#", queued.ussdCode)
        assertFalse(queued.toString().contains(SYNTHETIC_PIN))
        val notification = notifier.payments.single()
        assertEquals("Payment received", notification.first)
        assertFalse(notification.second.contains(SYNTHETIC_PIN))
        assertFalse(notification.toString().contains(SYNTHETIC_PIN))
    }
}
