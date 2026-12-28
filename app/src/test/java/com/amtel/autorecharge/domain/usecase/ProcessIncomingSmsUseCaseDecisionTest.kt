package com.amtel.autorecharge.domain.usecase

import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.ExternalRechargeEntity
import com.amtel.autorecharge.data.local.entity.TransactionEntity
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
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Branch decisions for an incoming payment: queue vs review vs invalid amount vs master-off. */
class ProcessIncomingSmsUseCaseDecisionTest {

    private val timestamp = 1_700_000_000_000L
    private val customer = CustomerEntity(
        id = 7L,
        name = "Test Customer",
        payingNumber = "0711111111",
        rechargeNumber = "717277574",
        plan = PlanType.BULAAL
    )

    private fun payment(amount: Double = 5.0) = ParsedSms.Payment(
        provider = "SAHAL",
        senderName = "SAHAL",
        payingNumber = customer.payingNumber,
        amount = amount,
        rawSms = "Payment received",
        uniqueKey = "SAHAL-$amount",
        timestamp = timestamp,
        fingerprint = "fp-$amount"
    )

    private fun useCase(
        forCustomer: CustomerEntity = customer,
        database: FakeIncomingSmsDatabaseOps = FakeIncomingSmsDatabaseOps(),
        transactionRepository: FakeTransactionRepository = FakeTransactionRepository(),
        externalRechargeRepository: FakeExternalRechargeRepository = FakeExternalRechargeRepository(),
        bundleRepository: FakeBundleRepository = FakeBundleRepository(),
        settings: FakeRechargeSettings = FakeRechargeSettings(),
        queue: FakeRechargeQueue = FakeRechargeQueue(),
        notifier: FakeSmsNotifier = FakeSmsNotifier(),
        debtRepository: com.amtel.autorecharge.testing.FakeDebtRepository = com.amtel.autorecharge.testing.FakeDebtRepository()
    ) = ProcessIncomingSmsUseCase(
        database = database,
        customerRepository = FakeCustomerRepository(forCustomer),
        transactionRepository = transactionRepository,
        externalRechargeRepository = externalRechargeRepository,
        amtelSalesEventRepository = FakeAmtelSalesEventRepository(),
        unknownPaymentRepository = FakeUnknownPaymentRepository(),
        ignoredNumberRepository = FakeIgnoredNumberRepository(),
        bundleRepository = bundleRepository,
        settings = settings,
        ussdQueueManager = queue,
        notificationHelper = notifier,
        walletBalanceRepository = FakeWalletBalanceRepository(),
        debtRepository = debtRepository
    )

    @Test
    fun `external recharge in the review window is held for manual review`() = runTest {
        val database = FakeIncomingSmsDatabaseOps()
        val queue = FakeRechargeQueue()
        val external = FakeExternalRechargeRepository().apply {
            recent = ExternalRechargeEntity(
                confirmationRef = "EXT-1",
                rechargeNumber = customer.rechargeNumber,
                amount = 5.0,
                newEvcBalance = 20.0,
                timestamp = timestamp
            )
        }

        useCase(database = database, externalRechargeRepository = external, queue = queue)(payment())

        val stored = database.transactions.single()
        assertEquals(TransactionStatus.MANUAL_REVIEW, stored.status)
        assertTrue(stored.errorMessage.orEmpty().contains("EXT-1"))
        assertTrue(queue.requests.isEmpty())
    }

    @Test
    fun `recent manual recharge is held for manual review`() = runTest {
        val database = FakeIncomingSmsDatabaseOps()
        val queue = FakeRechargeQueue()
        val transactions = FakeTransactionRepository().apply {
            recentManualRecharge = TransactionEntity(
                uniqueKey = "MANUAL-1",
                provider = "AMTEL",
                customerName = customer.name,
                payingNumber = customer.payingNumber,
                rechargeNumber = customer.rechargeNumber,
                amount = 5.0,
                plan = customer.plan,
                ussdCode = "*918#",
                status = TransactionStatus.QUEUED,
                rawSms = "manual",
                timestamp = timestamp
            )
        }

        useCase(database = database, transactionRepository = transactions, queue = queue)(payment())

        val stored = database.transactions.single()
        assertEquals(TransactionStatus.MANUAL_REVIEW, stored.status)
        assertTrue(stored.errorMessage.orEmpty().contains("manual recharge"))
        assertTrue(queue.requests.isEmpty())
    }

    @Test
    fun `amount outside the plan bundles is invalid and not queued`() = runTest {
        val database = FakeIncomingSmsDatabaseOps()
        val queue = FakeRechargeQueue()
        val notifier = FakeSmsNotifier()

        useCase(
            database = database,
            bundleRepository = FakeBundleRepository(validAmount = false),
            queue = queue,
            notifier = notifier
        )(payment(amount = 999.0))

        assertEquals(TransactionStatus.INVALID_AMOUNT, database.transactions.single().status)
        assertTrue(queue.requests.isEmpty())
        assertEquals("Invalid Amount", notifier.payments.single().first)
    }

    @Test
    fun `payment from a paused customer is recorded for review`() = runTest {
        val database = FakeIncomingSmsDatabaseOps()
        val queue = FakeRechargeQueue()
        val notifier = FakeSmsNotifier()

        useCase(
            forCustomer = customer.copy(isEnabled = false),
            database = database,
            queue = queue,
            notifier = notifier
        )(payment())

        val stored = database.transactions.single()
        assertEquals(TransactionStatus.MANUAL_REVIEW, stored.status)
        assertEquals("Receiving payments is off for this customer", stored.errorMessage)
        assertTrue(queue.requests.isEmpty())
        assertEquals("Payment from a paused customer", notifier.payments.single().first)
    }

    @Test
    fun `master switch off records a review transaction instead of queueing`() = runTest {
        val database = FakeIncomingSmsDatabaseOps()
        val queue = FakeRechargeQueue()
        val settings = FakeRechargeSettings().apply { masterSwitch.value = false }
        val notifier = FakeSmsNotifier()

        useCase(
            database = database,
            settings = settings,
            queue = queue,
            notifier = notifier
        )(payment())

        val stored = database.transactions.single()
        assertEquals(TransactionStatus.MANUAL_REVIEW, stored.status)
        assertEquals("Automatic recharge was off when this payment was received", stored.errorMessage)
        assertTrue(queue.requests.isEmpty())
        assertEquals("Payment received while recharge was off", notifier.payments.single().first)
    }
}
