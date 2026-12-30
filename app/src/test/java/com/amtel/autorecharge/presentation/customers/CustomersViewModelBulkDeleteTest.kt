package com.amtel.autorecharge.presentation.customers

import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.model.CustomerRechargeSummary
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.repository.CustomerRepository
import com.amtel.autorecharge.domain.usecase.ExecuteRechargeUseCase
import com.amtel.autorecharge.testing.FakeBundleRepository
import com.amtel.autorecharge.testing.FakeCustomerSyncRepository
import com.amtel.autorecharge.testing.FakeDebtRepository
import com.amtel.autorecharge.testing.FakeIgnoredNumberRepository
import com.amtel.autorecharge.testing.FakeRechargeQueue
import com.amtel.autorecharge.testing.FakeRechargeSettings
import com.amtel.autorecharge.testing.FakeTransactionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** Bulk delete and Undo behavior for the Customers screen state holder. */
@OptIn(ExperimentalCoroutinesApi::class)
class CustomersViewModelBulkDeleteTest {

    private class InMemoryCustomerRepository(seed: List<CustomerEntity>) : CustomerRepository {
        val rows = MutableStateFlow(seed)
        val deletedIds = mutableListOf<Long>()
        val savedIds = mutableListOf<Long>()
        var updatedCount = 0

        override fun getAll(): Flow<List<CustomerEntity>> = rows.map { list ->
            list.filter { it.deletedAt == null }
        }

        override suspend fun getAllIncludingDeleted(): List<CustomerEntity> = rows.value
        override suspend fun getById(id: Long): CustomerEntity? = rows.value.firstOrNull { it.id == id }

        override suspend fun findBySyncId(syncId: String): CustomerEntity? =
            rows.value.firstOrNull { it.syncId == syncId }

        override suspend fun findByNumber(number: String): CustomerEntity? =
            rows.value.firstOrNull { it.deletedAt == null && it.payingNumber == number }

        override suspend fun findByAnyNumberExcept(number: String, excludeId: Long): CustomerEntity? =
            rows.value.firstOrNull {
                it.deletedAt == null && it.id != excludeId &&
                    listOfNotNull(it.payingNumber, it.payingNumber2, it.rechargeNumber).contains(number)
            }

        override fun search(query: String): Flow<List<CustomerEntity>> = getAll()

        override fun observeRechargeSummaries(): Flow<List<CustomerRechargeSummary>> =
            MutableStateFlow(emptyList())

        override fun observeCount(): Flow<Int> = getAll().map { it.size }

        override suspend fun save(customer: CustomerEntity, queueSync: Boolean): Long {
            val current = rows.value.firstOrNull { it.id == customer.id }
            val saved = if (current == null) {
                customer
            } else {
                customer.copy(
                    entityVersion = current.entityVersion + 1,
                    updatedAt = System.currentTimeMillis(),
                    deletedAt = null
                )
            }
            rows.value = if (current == null) {
                rows.value + saved
            } else {
                rows.value.map { if (it.id == saved.id) saved else it }
            }
            savedIds += saved.id
            return saved.id
        }

        override suspend fun update(customer: CustomerEntity) {
            rows.value = rows.value.map {
                if (it.id == customer.id) {
                    customer.copy(
                        entityVersion = it.entityVersion + 1,
                        updatedAt = System.currentTimeMillis()
                    )
                } else {
                    it
                }
            }
            updatedCount++
        }

        override suspend fun delete(customer: CustomerEntity) {
            val deletedAt = System.currentTimeMillis()
            rows.value = rows.value.map {
                if (it.id == customer.id && it.deletedAt == null) {
                    it.copy(entityVersion = it.entityVersion + 1, updatedAt = deletedAt, deletedAt = deletedAt)
                } else {
                    it
                }
            }
            deletedIds += customer.id
        }

        override suspend fun count(): Int = rows.value.count { it.deletedAt == null }
    }

    private val first = customer(1L, "Asha")
    private val second = customer(2L, "Bashiir")
    private val third = customer(3L, "Cumar")

    private fun customer(id: Long, name: String) = CustomerEntity(
        id = id,
        name = name,
        payingNumber = "700000$id",
        rechargeNumber = "710000$id",
        plan = PlanType.BULAAL,
        entityVersion = 1
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(repo: InMemoryCustomerRepository): CustomersViewModel = CustomersViewModel(
        customerRepository = repo,
        ignoredNumberRepository = FakeIgnoredNumberRepository(),
        bundleRepository = FakeBundleRepository(),
        executeRecharge = ExecuteRechargeUseCase(
            FakeTransactionRepository(),
            FakeRechargeQueue(),
            FakeRechargeSettings()
        ),
        transactionRepository = FakeTransactionRepository(),
        customerSyncRepository = FakeCustomerSyncRepository(),
        debtRepository = FakeDebtRepository()
    )

    @Test
    fun `deleteCustomers tombstones every selected customer and keeps the rest`() = runTest {
        val repo = InMemoryCustomerRepository(listOf(first, second, third))
        val viewModel = createViewModel(repo)

        viewModel.deleteCustomers(listOf(first, third))
        advanceUntilIdle()

        assertEquals(listOf(1L, 3L), repo.deletedIds)
        assertNotNull(repo.getById(1L)?.deletedAt)
        assertNotNull(repo.getById(3L)?.deletedAt)
        assertNull(repo.getById(2L)?.deletedAt)
        assertEquals(2, repo.getById(1L)?.entityVersion)
    }

    @Test
    fun `restoreCustomers clears all tombstones above the deleted version`() = runTest {
        val repo = InMemoryCustomerRepository(listOf(first, second, third))
        val viewModel = createViewModel(repo)
        val deleted = listOf(first, second, third)

        viewModel.deleteCustomers(deleted)
        advanceUntilIdle()
        viewModel.restoreCustomers(deleted)
        advanceUntilIdle()

        assertEquals(listOf(1L, 2L, 3L), repo.savedIds)
        deleted.forEach { original ->
            val restored = repo.getById(original.id)
            assertNull(restored?.deletedAt)
            assertEquals(3, restored?.entityVersion)
        }
        assertEquals(3, repo.count())
    }

    @Test
    fun `single delete and undo delegates to the bulk path`() = runTest {
        val repo = InMemoryCustomerRepository(listOf(first, second))
        val viewModel = createViewModel(repo)

        viewModel.deleteCustomer(second)
        advanceUntilIdle()
        assertNotNull(repo.getById(2L)?.deletedAt)

        viewModel.restoreCustomer(second)
        advanceUntilIdle()
        assertNull(repo.getById(2L)?.deletedAt)
        assertEquals(2, repo.count())
    }

    @Test
    fun `setEnabled changes only differing rows and restoreEnabled undoes them`() = runTest {
        val pausedSecond = second.copy(isEnabled = false)
        val repo = InMemoryCustomerRepository(listOf(first, pausedSecond, third))
        val viewModel = createViewModel(repo)
        val previous = listOf(first.id to first.isEnabled, pausedSecond.id to pausedSecond.isEnabled)

        viewModel.setEnabled(listOf(first, pausedSecond), enabled = false)
        advanceUntilIdle()

        assertEquals(false, repo.getById(1L)?.isEnabled)
        assertEquals(false, repo.getById(2L)?.isEnabled)
        assertEquals(true, repo.getById(3L)?.isEnabled)
        assertEquals(1, repo.updatedCount)

        viewModel.restoreEnabled(previous)
        advanceUntilIdle()

        assertEquals(true, repo.getById(1L)?.isEnabled)
        assertEquals(false, repo.getById(2L)?.isEnabled)
    }

    @Test
    fun `restoreEnabled keeps newer edits on the current row`() = runTest {
        val repo = InMemoryCustomerRepository(listOf(first))
        val viewModel = createViewModel(repo)

        viewModel.setEnabled(listOf(first), enabled = false)
        advanceUntilIdle()
        repo.rows.value = listOf(repo.getById(1L)!!.copy(name = "Renamed"))

        viewModel.restoreEnabled(listOf(1L to true))
        advanceUntilIdle()

        assertEquals("Renamed", repo.getById(1L)?.name)
        assertEquals(true, repo.getById(1L)?.isEnabled)
    }

    @Test
    fun `empty delete and restore calls do nothing`() = runTest {
        val repo = InMemoryCustomerRepository(listOf(first))
        val viewModel = createViewModel(repo)

        viewModel.deleteCustomers(emptyList())
        viewModel.restoreCustomers(emptyList())
        advanceUntilIdle()

        assertEquals(emptyList<Long>(), repo.deletedIds)
        assertEquals(emptyList<Long>(), repo.savedIds)
    }
}
