package com.amtel.autorecharge.domain.usecase

import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.domain.model.ParsedSms
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.testing.FakeAmtelSalesEventRepository
import com.amtel.autorecharge.testing.FakeBundleRepository
import com.amtel.autorecharge.testing.FakeCustomerRepository
import com.amtel.autorecharge.testing.FakeDebtRepository
import com.amtel.autorecharge.testing.FakeExternalRechargeRepository
import com.amtel.autorecharge.testing.FakeIgnoredNumberRepository
import com.amtel.autorecharge.testing.FakeIncomingSmsDatabaseOps
import com.amtel.autorecharge.testing.FakeRechargeQueue
import com.amtel.autorecharge.testing.FakeRechargeSettings
import com.amtel.autorecharge.testing.FakeSmsNotifier
import com.amtel.autorecharge.testing.FakeTransactionRepository
import com.amtel.autorecharge.testing.FakeUnknownPaymentRepository
import com.amtel.autorecharge.testing.FakeWalletBalanceRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ProcessIncomingSmsBulaalLiteExceptionTest {

    @Test
    fun `bulaal lite 0 25 payment queues bulaal zone 1 code`() = runTest {
        assertQueuedCode(0.25, "*918*717277574*025*PIN#")
    }

    @Test
    fun `bulaal lite 0 10 payment queues tanaad zone 2 code`() = runTest {
        assertQueuedCode(0.1, "*970*717277574*01*PIN#")
    }

    private suspend fun assertQueuedCode(amount: Double, expectedMaskedCode: String) {
        val customer = CustomerEntity(
            id = 11L,
            name = "Lite Customer",
            payingNumber = "0711111111",
            rechargeNumber = "717277574",
            plan = PlanType.BULAAL_LITE
        )
        val database = FakeIncomingSmsDatabaseOps()
        val queue = FakeRechargeQueue()
        val payment = ParsedSms.Payment(
            provider = "SAHAL",
            senderName = "SAHAL",
            payingNumber = customer.payingNumber,
            amount = amount,
            rawSms = "Simulated payment",
            uniqueKey = "SAHAL-LITE-$amount",
            timestamp = 1_700_000_000_000L,
            fingerprint = "fp-lite-$amount"
        )

        ProcessIncomingSmsUseCase(
            database = database,
            customerRepository = FakeCustomerRepository(customer),
            transactionRepository = FakeTransactionRepository(),
            externalRechargeRepository = FakeExternalRechargeRepository(),
            amtelSalesEventRepository = FakeAmtelSalesEventRepository(),
            unknownPaymentRepository = FakeUnknownPaymentRepository(),
            ignoredNumberRepository = FakeIgnoredNumberRepository(),
            bundleRepository = FakeBundleRepository(),
            settings = FakeRechargeSettings(pin = "1234"),
            ussdQueueManager = queue,
            notificationHelper = FakeSmsNotifier(),
            walletBalanceRepository = FakeWalletBalanceRepository(),
            debtRepository = FakeDebtRepository()
        )(payment)

        val stored = database.transactions.single()
        assertEquals(TransactionStatus.QUEUED, stored.status)
        assertEquals(PlanType.BULAAL_LITE, stored.plan)
        assertEquals(expectedMaskedCode, stored.ussdCode)
        assertEquals(expectedMaskedCode, queue.requests.single().ussdCode)
    }
}
