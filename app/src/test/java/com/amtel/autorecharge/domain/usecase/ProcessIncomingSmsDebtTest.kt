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
import org.junit.Assert.assertTrue
import org.junit.Test

class ProcessIncomingSmsDebtTest {

    private val timestamp = 1_700_000_000_000L
    private val baseCustomer = CustomerEntity(
        id = 7L,
        name = "Debt Customer",
        payingNumber = "0711111111",
        rechargeNumber = "717277574",
        plan = PlanType.BULAAL,
        debtAmount = 5.0
    )

    private fun payment(amount: Double, key: String = "PAY-$amount") = ParsedSms.Payment(
        provider = "SAHAL",
        senderName = "SAHAL",
        payingNumber = baseCustomer.payingNumber,
        amount = amount,
        rawSms = "Payment received",
        uniqueKey = key,
        timestamp = timestamp,
        fingerprint = "fp-$key"
    )

    private fun useCase(
        customer: CustomerEntity = baseCustomer,
        database: FakeIncomingSmsDatabaseOps,
        debt: FakeDebtRepository,
        queue: FakeRechargeQueue,
        notifier: FakeSmsNotifier,
        settings: FakeRechargeSettings = FakeRechargeSettings(),
        transactions: FakeTransactionRepository = FakeTransactionRepository()
    ) = ProcessIncomingSmsUseCase(
        database = database,
        customerRepository = FakeCustomerRepository(customer),
        transactionRepository = transactions,
        externalRechargeRepository = FakeExternalRechargeRepository(),
        amtelSalesEventRepository = FakeAmtelSalesEventRepository(),
        unknownPaymentRepository = FakeUnknownPaymentRepository(),
        ignoredNumberRepository = FakeIgnoredNumberRepository(),
        bundleRepository = FakeBundleRepository(),
        settings = settings,
        ussdQueueManager = queue,
        notificationHelper = notifier,
        walletBalanceRepository = FakeWalletBalanceRepository(),
        debtRepository = debt
    )

    @Test
    fun `underpayment reduces debt and never queues a recharge`() = runTest {
        val database = FakeIncomingSmsDatabaseOps()
        val debt = FakeDebtRepository().apply {
            result = com.amtel.autorecharge.domain.repository.DebtApplicationResult(
                appliedAmount = 2.0,
                balanceBefore = 5.0,
                balanceAfter = 3.0,
                cleared = false,
                excessAmount = 0.0
            )
        }
        val queue = FakeRechargeQueue()
        val notifier = FakeSmsNotifier()

        useCase(database = database, debt = debt, queue = queue, notifier = notifier)(
            payment(2.0)
        )

        val stored = database.transactions.single()
        assertEquals(TransactionStatus.DEBT_APPLIED, stored.status)
        assertEquals(2.0, stored.amount, 0.0001)
        assertTrue(stored.errorMessage.orEmpty().contains("Remaining debt"))
        assertEquals(1, debt.applications.size)
        assertEquals(2.0, debt.applications.single().second, 0.0001)
        assertTrue(queue.requests.isEmpty())
        assertEquals("Payment applied to debt", notifier.payments.single().first)
    }

    @Test
    fun `exact payment clears debt and does not queue`() = runTest {
        val database = FakeIncomingSmsDatabaseOps()
        val debt = FakeDebtRepository()
        val queue = FakeRechargeQueue()
        val notifier = FakeSmsNotifier()

        useCase(database = database, debt = debt, queue = queue, notifier = notifier)(
            payment(5.0)
        )

        val stored = database.transactions.single()
        assertEquals(TransactionStatus.DEBT_APPLIED, stored.status)
        assertTrue(stored.errorMessage.orEmpty().contains("Debt cleared"))
        assertTrue(queue.requests.isEmpty())
        assertEquals("Debt cleared", notifier.payments.single().first)
    }

    @Test
    fun `overpayment splits debt applied and manual review rows`() = runTest {
        val database = FakeIncomingSmsDatabaseOps()
        val debt = FakeDebtRepository()
        val queue = FakeRechargeQueue()
        val notifier = FakeSmsNotifier()

        useCase(database = database, debt = debt, queue = queue, notifier = notifier)(
            payment(8.0)
        )

        assertEquals(2, database.transactions.size)
        val debtRow = database.transactions.first { it.status == TransactionStatus.DEBT_APPLIED }
        val reviewRow = database.transactions.first { it.status == TransactionStatus.MANUAL_REVIEW }
        assertEquals(5.0, debtRow.amount, 0.0001)
        assertEquals("PAY-8.0#debt", debtRow.uniqueKey)
        assertEquals(3.0, reviewRow.amount, 0.0001)
        assertEquals("PAY-8.0", reviewRow.uniqueKey)
        assertEquals("fp-PAY-8.0", reviewRow.fingerprint)
        assertTrue(reviewRow.errorMessage.orEmpty().contains("Excess"))
        assertEquals(1, debt.applications.size)
        assertEquals(5.0, debt.applications.single().second, 0.0001)
        assertTrue(queue.requests.isEmpty())
        assertEquals("Debt cleared, excess needs review", notifier.payments.single().first)
    }

    @Test
    fun `duplicate debt payment is applied only once`() = runTest {
        val database = FakeIncomingSmsDatabaseOps()
        val debt = FakeDebtRepository()
        val queue = FakeRechargeQueue()
        val notifier = FakeSmsNotifier()
        val useCase = useCase(database = database, debt = debt, queue = queue, notifier = notifier)

        useCase(payment(2.0))
        useCase(payment(2.0))

        assertEquals(1, database.transactions.size)
        assertEquals(1, debt.applications.size)
        assertEquals(1, notifier.payments.size)
    }

    @Test
    fun `master switch off still applies debt without queueing`() = runTest {
        val database = FakeIncomingSmsDatabaseOps()
        val debt = FakeDebtRepository()
        val queue = FakeRechargeQueue()
        val notifier = FakeSmsNotifier()
        val settings = FakeRechargeSettings().apply { masterSwitch.value = false }

        useCase(
            database = database,
            debt = debt,
            queue = queue,
            notifier = notifier,
            settings = settings
        )(payment(2.0))

        assertEquals(TransactionStatus.DEBT_APPLIED, database.transactions.single().status)
        assertEquals(1, debt.applications.size)
        assertTrue(queue.requests.isEmpty())
    }

    @Test
    fun `paused customer with debt still goes to review`() = runTest {
        val database = FakeIncomingSmsDatabaseOps()
        val debt = FakeDebtRepository()
        val queue = FakeRechargeQueue()
        val notifier = FakeSmsNotifier()

        useCase(
            customer = baseCustomer.copy(isEnabled = false),
            database = database,
            debt = debt,
            queue = queue,
            notifier = notifier
        )(payment(2.0))

        val stored = database.transactions.single()
        assertEquals(TransactionStatus.MANUAL_REVIEW, stored.status)
        assertEquals("Receiving payments is off for this customer", stored.errorMessage)
        assertTrue(debt.applications.isEmpty())
        assertTrue(queue.requests.isEmpty())
    }
}
