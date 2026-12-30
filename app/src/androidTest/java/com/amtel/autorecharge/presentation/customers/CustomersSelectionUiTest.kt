package com.amtel.autorecharge.presentation.customers

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.model.CustomerRechargeSummary
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.repository.CustomerRepository
import com.amtel.autorecharge.domain.usecase.ExecuteRechargeUseCase
import com.amtel.autorecharge.presentation.theme.CasriDataAmtelTheme
import com.amtel.autorecharge.testing.FakeBundleRepository
import com.amtel.autorecharge.testing.FakeCustomerSyncRepository
import com.amtel.autorecharge.testing.FakeDebtRepository
import com.amtel.autorecharge.testing.FakeIgnoredNumberRepository
import com.amtel.autorecharge.testing.FakeRechargeQueue
import com.amtel.autorecharge.testing.FakeRechargeSettings
import com.amtel.autorecharge.testing.FakeTransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Compose selection and bulk actions for the real Customers screen (simulated data only). */
@RunWith(AndroidJUnit4::class)
class CustomersSelectionUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class InMemoryCustomerRepository(seed: List<CustomerEntity>) : CustomerRepository {
        val rows = MutableStateFlow(seed)
        val deletedIds = mutableListOf<Long>()

        override fun getAll(): Flow<List<CustomerEntity>> = rows.map { list ->
            list.filter { it.deletedAt == null }
        }

        override suspend fun getAllIncludingDeleted(): List<CustomerEntity> = rows.value
        override suspend fun getById(id: Long): CustomerEntity? =
            rows.value.firstOrNull { it.id == id && it.deletedAt == null }

        override suspend fun findBySyncId(syncId: String): CustomerEntity? =
            rows.value.firstOrNull { it.syncId == syncId }

        override suspend fun findByNumber(number: String): CustomerEntity? =
            rows.value.firstOrNull { it.deletedAt == null && it.payingNumber == number }

        override suspend fun findByAnyNumberExcept(number: String, excludeId: Long): CustomerEntity? =
            rows.value.firstOrNull {
                it.deletedAt == null && it.id != excludeId &&
                    listOfNotNull(it.payingNumber, it.payingNumber2, it.rechargeNumber).contains(number)
            }

        override fun search(query: String): Flow<List<CustomerEntity>> = getAll().map { list ->
            val q = query.trim()
            if (q.isEmpty()) list else list.filter { customer ->
                customer.name.contains(q, ignoreCase = true) ||
                    customer.payingNumber.contains(q, ignoreCase = true) ||
                    customer.rechargeNumber.contains(q, ignoreCase = true)
            }
        }

        override fun observeRechargeSummaries(): Flow<List<CustomerRechargeSummary>> =
            MutableStateFlow(emptyList())

        override fun observeCount(): Flow<Int> = getAll().map { it.size }

        override suspend fun save(customer: CustomerEntity, queueSync: Boolean): Long = customer.id

        override suspend fun update(customer: CustomerEntity) {
            rows.value = rows.value.map {
                if (it.id == customer.id) {
                    customer.copy(entityVersion = it.entityVersion + 1, updatedAt = System.currentTimeMillis())
                } else {
                    it
                }
            }
        }

        override suspend fun delete(customer: CustomerEntity) {
            val now = System.currentTimeMillis()
            rows.value = rows.value.map {
                if (it.id == customer.id && it.deletedAt == null) {
                    it.copy(entityVersion = it.entityVersion + 1, updatedAt = now, deletedAt = now)
                } else {
                    it
                }
            }
            deletedIds += customer.id
        }

        override suspend fun count(): Int = rows.value.count { it.deletedAt == null }
    }

    private fun customer(id: Long, name: String, enabled: Boolean = true) = CustomerEntity(
        id = id,
        name = name,
        payingNumber = "700000$id",
        rechargeNumber = "710000$id",
        plan = PlanType.BULAAL,
        isEnabled = enabled,
        entityVersion = 1
    )

    private val asha = customer(1L, "Asha")
    private val bashiir = customer(2L, "Bashiir")

    private fun showScreen(seed: List<CustomerEntity>): InMemoryCustomerRepository {
        val repo = InMemoryCustomerRepository(seed)
        val viewModel = CustomersViewModel(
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
        composeRule.setContent {
            CasriDataAmtelTheme {
                CustomersScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()
        return repo
    }

    @Test
    fun normalModeOpensDetailsWithoutSelectionControls() {
        showScreen(listOf(asha, bashiir))

        composeRule.onNodeWithText("Asha").assertIsDisplayed()
        composeRule.onNodeWithText("Select customer").assertDoesNotExist()
        composeRule.onNodeWithText("Select").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Add customer").assertIsDisplayed()
        composeRule.onNodeWithText("Asha").performClick()

        composeRule.onNodeWithText("Receiving payments").assertIsDisplayed()
    }

    @Test
    fun selectButtonIsHiddenWhenThereAreNoCustomers() {
        showScreen(emptyList())

        composeRule.onNodeWithText("No customers yet").assertIsDisplayed()
        composeRule.onNodeWithText("Select").assertDoesNotExist()
    }

    @Test
    fun selectionModeHidesAddTogglesOneCustomerAndDeletesSelection() {
        val repo = showScreen(listOf(asha, bashiir))
        composeRule.onNodeWithText("Select").performClick()

        composeRule.onNodeWithText("Cancel").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Add customer").assertDoesNotExist()
        composeRule.onAllNodesWithText("Select customer").assertCountEquals(2)
        composeRule.onNodeWithText("Delete").assertIsNotEnabled()
        composeRule.onAllNodesWithText("Select customer")[0].performClick()

        composeRule.onNodeWithText("Selected").assertIsDisplayed()
        composeRule.onNodeWithText("Pause (1)").assertIsEnabled()
        composeRule.onNodeWithText("Delete (1)").assertIsEnabled().performClick()
        composeRule.onNodeWithText("Delete customer?").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").performClick()

        composeRule.waitUntil { repo.deletedIds == listOf(1L) }
        composeRule.onNodeWithText("Cancel").assertDoesNotExist()
    }

    @Test
    fun selectAllDeletesEveryCustomerAndDeselectAllClearsSelection() {
        val repo = showScreen(listOf(asha, bashiir))
        composeRule.onNodeWithText("Select").performClick()
        composeRule.onNodeWithText("Select all (2)").performClick()
        composeRule.onNodeWithText("Deselect all").performClick()
        composeRule.onNodeWithText("Delete").assertIsNotEnabled()

        composeRule.onNodeWithText("Select all (2)").performClick()
        composeRule.onNodeWithText("Delete (2)").performClick()
        composeRule.onNodeWithText("Delete 2 customers?").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").performClick()

        composeRule.waitUntil { repo.deletedIds.sorted() == listOf(1L, 2L) }
    }

    @Test
    fun filteringDropsHiddenSelectionsSoClearingTheFilterCannotSelectThem() {
        showScreen(listOf(asha, bashiir))
        composeRule.onNodeWithText("Select").performClick()
        composeRule.onAllNodesWithText("Select customer")[0].performClick() // Asha
        composeRule.onNodeWithText("Search name or number").performTextInput("Bashiir")
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Select customer").fetchSemanticsNodes().size == 1
        }

        composeRule.onNodeWithText("Select customer").performClick() // Bashiir
        composeRule.onNodeWithText("Selected").assertIsDisplayed()
        composeRule.onNodeWithText("Delete (1)").assertIsEnabled()

        composeRule.onNodeWithContentDescription("Clear search").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Select customer").fetchSemanticsNodes().size == 1
        }
        composeRule.onNodeWithText("Delete (1)").assertIsDisplayed()
        composeRule.onNodeWithText("Select all (2)").assertIsDisplayed()
    }

    @Test
    fun bulkPauseCountsOnlyRowsThatWillChangeAndUndoRestoresThem() {
        val pausedBashiir = bashiir.copy(isEnabled = false)
        val repo = showScreen(listOf(asha, pausedBashiir))
        composeRule.onNodeWithText("Select").performClick()
        composeRule.onAllNodesWithText("Select customer")[0].performClick() // Asha, active
        composeRule.onAllNodesWithText("Select customer")[0].performClick() // Bashiir, paused

        composeRule.onNodeWithText("Pause (1)").assertIsEnabled().performClick()
        composeRule.waitUntil { !repo.rows.value.first { it.id == 1L }.isEnabled }
        composeRule.onNodeWithText("Customer paused").assertIsDisplayed()
        composeRule.onNodeWithText("Undo").performClick()

        composeRule.waitUntil { repo.rows.value.first { it.id == 1L }.isEnabled }
        assertEquals(false, repo.rows.value.first { it.id == 2L }.isEnabled)
    }

    @Test
    fun androidBackExitsSelectionModeBeforeLeavingTheScreen() {
        showScreen(listOf(asha, bashiir))
        composeRule.onNodeWithText("Select").performClick()
        composeRule.onAllNodesWithText("Select customer")[0].performClick()
        composeRule.onNodeWithText("Cancel").assertIsDisplayed()

        pressBack()

        composeRule.onNodeWithText("Cancel").assertDoesNotExist()
        composeRule.onAllNodesWithText("Select customer").assertCountEquals(2)
    }
}
