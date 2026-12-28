package com.amtel.autorecharge.domain.usecase

import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.domain.model.ParsedSms
import com.amtel.autorecharge.domain.model.PlanType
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
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The automatic-recharge notification includes today's confirmed automatic total. */
class ProcessIncomingSmsNotificationTest {

    private val customer = CustomerEntity(
        id = 7L,
        name = "Asha",
        payingNumber = "0711111111",
        rechargeNumber = "717277574",
        plan = PlanType.BULAAL
    )

    private fun payment(amount: Double = 0.5) = ParsedSms.Payment(
        provider = "SAHAL",
        senderName = "SAHAL",
        payingNumber = customer.payingNumber,
        amount = amount,
        rawSms = "Payment received",
        uniqueKey = "SAHAL-$amount",
        timestamp = 1_700_000_000_000L,
        fingerprint = "fp-$amount"
    )

    private fun useCase(
        transactions: FakeTransactionRepository,
        notifier: FakeSmsNotifier,
        bundles: FakeBundleRepository = FakeBundleRepository()
    ) = ProcessIncomingSmsUseCase(
        database = FakeIncomingSmsDatabaseOps(),
        customerRepository = FakeCustomerRepository(customer),
        transactionRepository = transactions,
        externalRechargeRepository = FakeExternalRechargeRepository(),
        amtelSalesEventRepository = FakeAmtelSalesEventRepository(),
        unknownPaymentRepository = FakeUnknownPaymentRepository(),
        ignoredNumberRepository = FakeIgnoredNumberRepository(),
        bundleRepository = bundles,
        settings = FakeRechargeSettings(),
        ussdQueueManager = FakeRechargeQueue(),
        notificationHelper = notifier,
        walletBalanceRepository = FakeWalletBalanceRepository(),
        debtRepository = com.amtel.autorecharge.testing.FakeDebtRepository()
    )

    @Test
    fun `queued automatic recharge notification shows today's confirmed automatic count and total`() = runTest {
        val transactions = FakeTransactionRepository().apply { todayAutomaticStats = 3 to 7.50 }
        val notifier = FakeSmsNotifier()

        useCase(transactions, notifier)(payment())

        val notification = notifier.payments.single()
        assertEquals("Payment received", notification.first)
        assertTrue(notification.second.contains("Asha: \$0.50 recharge queued"))
        assertTrue(notification.second.contains("3 automatic recharges completed today (\$7.50)"))
    }

    @Test
    fun `invalid amount notification does not show the automatic total`() = runTest {
        val transactions = FakeTransactionRepository().apply { todayAutomaticStats = 3 to 7.50 }
        val notifier = FakeSmsNotifier()

        useCase(transactions, notifier, FakeBundleRepository(validAmount = false))(payment())

        assertEquals("Invalid Amount", notifier.payments.single().first)
        assertFalse(notifier.payments.single().second.contains("automatic recharges completed today"))
    }
}
