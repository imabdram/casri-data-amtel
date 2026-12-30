package com.amtel.autorecharge.presentation.customers

import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.repository.CustomerSyncStatus
import com.amtel.autorecharge.domain.repository.CustomerSyncUiState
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
import org.junit.Before
import org.junit.Test

/** Foreground refresh policy behavior in the Customers screen state holder. */
@OptIn(ExperimentalCoroutinesApi::class)
class CustomersViewModelSyncRefreshTest {

    private val customer = CustomerEntity(
        id = 7L,
        name = "Test Customer",
        payingNumber = "0711111111",
        rechargeNumber = "717277574",
        plan = PlanType.BULAAL
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): Pair<CustomersViewModel, FakeCustomerSyncRepository> {
        val sync = FakeCustomerSyncRepository()
        val viewModel = CustomersViewModel(
            customerRepository = FakeCustomerRepository(customer),
            ignoredNumberRepository = FakeIgnoredNumberRepository(),
            bundleRepository = FakeBundleRepository(),
            executeRecharge = ExecuteRechargeUseCase(
                FakeTransactionRepository(),
                FakeRechargeQueue(),
                FakeRechargeSettings()
            ),
            transactionRepository = FakeTransactionRepository(),
            customerSyncRepository = sync,
            debtRepository = FakeDebtRepository()
        )
        return viewModel to sync
    }

    @Test
    fun `stale refresh syncs without resetting search or tab state`() = runTest {
        val (viewModel, sync) = createViewModel()
        sync.stateFlow.value = CustomerSyncUiState(
            canSync = true,
            status = CustomerSyncStatus.SYNCED,
            lastSuccessfulSyncAt = null
        )
        viewModel.setSearchQuery("keep this search")
        viewModel.setTab(1)

        viewModel.refreshIfStale()
        advanceUntilIdle()

        assertEquals(1, sync.syncCalls)
        assertEquals("keep this search", viewModel.state.value.searchQuery)
        assertEquals(1, viewModel.state.value.selectedTab)
    }

    @Test
    fun `fresh or unavailable sync does not refresh`() = runTest {
        val (viewModel, sync) = createViewModel()
        sync.stateFlow.value = CustomerSyncUiState(
            canSync = true,
            status = CustomerSyncStatus.SYNCED,
            lastSuccessfulSyncAt = System.currentTimeMillis()
        )
        viewModel.refreshIfStale()
        advanceUntilIdle()
        assertEquals(0, sync.syncCalls)

        sync.stateFlow.value = CustomerSyncUiState(canSync = false, status = CustomerSyncStatus.OFFLINE)
        viewModel.refreshIfStale()
        advanceUntilIdle()
        assertEquals(0, sync.syncCalls)
    }

    @Test
    fun `repeated calls while syncing do not start duplicate syncs`() = runTest {
        val (viewModel, sync) = createViewModel()
        sync.stateFlow.value = CustomerSyncUiState(
            canSync = true,
            status = CustomerSyncStatus.SYNCING,
            lastSuccessfulSyncAt = null
        )

        repeat(5) { viewModel.refreshIfStale() }
        advanceUntilIdle()

        assertEquals(0, sync.syncCalls)
    }
}
