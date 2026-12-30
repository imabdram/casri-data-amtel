package com.amtel.autorecharge.presentation.customers

import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.usecase.ExecuteRechargeUseCase
import com.amtel.autorecharge.testing.FakeBundleRepository
import com.amtel.autorecharge.testing.FakeCustomerRepository
import com.amtel.autorecharge.testing.FakeCustomerSyncRepository
import com.amtel.autorecharge.testing.FakeDebtRepository
import com.amtel.autorecharge.testing.FakeIgnoredNumberRepository
import com.amtel.autorecharge.testing.FakeRechargeQueue
import com.amtel.autorecharge.testing.FakeRechargeSettings
import com.amtel.autorecharge.testing.FakeTransactionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Proves the Customer Details manual recharge requires a final confirmation: selecting a bundle
 * only stages it, cancel queues nothing, and confirm queues exactly once. Simulated data only.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CustomersViewModelRechargeConfirmationTest {

    private val customer = CustomerEntity(
        id = 7L,
        name = "Test Customer",
        payingNumber = "0711111111",
        rechargeNumber = "717277574",
        plan = PlanType.BULAAL
    )

    private class Harness(
        val viewModel: CustomersViewModel,
        val queue: FakeRechargeQueue,
        val transactions: FakeTransactionRepository
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createHarness(): Harness {
        val queue = FakeRechargeQueue()
        val transactions = FakeTransactionRepository()
        val viewModel = CustomersViewModel(
            customerRepository = FakeCustomerRepository(customer),
            ignoredNumberRepository = FakeIgnoredNumberRepository(),
            bundleRepository = FakeBundleRepository(),
            executeRecharge = ExecuteRechargeUseCase(
                transactions,
                queue,
                FakeRechargeSettings()
            ),
            transactionRepository = transactions,
            customerSyncRepository = FakeCustomerSyncRepository(),
            debtRepository = FakeDebtRepository()
        )
        return Harness(viewModel, queue, transactions)
    }

    @Test
    fun `selecting a bundle stages confirmation without queueing`() = runTest {
        val harness = createHarness()

        harness.viewModel.requestManualRecharge(customer, 2.5)
        advanceUntilIdle()

        val pending = harness.viewModel.pendingRecharge.value
        assertEquals(customer, pending?.customer)
        assertEquals("Test Customer", pending?.customer?.name)
        assertEquals("717277574", pending?.customer?.rechargeNumber)
        assertEquals(PlanType.BULAAL, pending?.plan)
        assertEquals(2.5, pending?.amount ?: -1.0, 0.0)
        assertTrue(harness.queue.requests.isEmpty())
    }

    @Test
    fun `cancel clears the pending recharge without queueing`() = runTest {
        val harness = createHarness()

        harness.viewModel.requestManualRecharge(customer, 2.5)
        harness.viewModel.cancelManualRecharge()
        advanceUntilIdle()

        assertNull(harness.viewModel.pendingRecharge.value)
        assertTrue(harness.queue.requests.isEmpty())
    }

    @Test
    fun `confirm queues exactly once even when confirmed twice`() = runTest {
        val harness = createHarness()

        harness.viewModel.requestManualRecharge(customer, 2.5)
        harness.viewModel.confirmManualRecharge()
        advanceUntilIdle()
        harness.viewModel.confirmManualRecharge()
        advanceUntilIdle()

        assertNull(harness.viewModel.pendingRecharge.value)
        assertEquals(1, harness.queue.requests.size)
        assertEquals(2.5, harness.queue.requests.single().amount, 0.0)
        assertEquals("717277574", harness.queue.requests.single().rechargeNumber)
        assertEquals(1, harness.transactions.inserted.size)
    }
}
