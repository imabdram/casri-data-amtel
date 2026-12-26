package com.amtel.autorecharge.presentation.customers

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.presentation.theme.CasriDataAmtelTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Compose selection and bulk-delete controls for the Customers list (simulated data only). */
@RunWith(AndroidJUnit4::class)
class CustomersSelectionUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun customer(id: Long, name: String) = CustomerEntity(
        id = id,
        name = name,
        payingNumber = "700000$id",
        rechargeNumber = "710000$id",
        plan = PlanType.BULAAL
    )

    private val customers = listOf(customer(1L, "Asha"), customer(2L, "Bashiir"))

    private fun showScreen(
        initialSelectionMode: Boolean,
        onOpen: (CustomerEntity) -> Unit = {},
        onDelete: (List<CustomerEntity>) -> Unit = {}
    ) {
        composeRule.setContent {
            CasriDataAmtelTheme {
                var selectionMode by remember { mutableStateOf(initialSelectionMode) }
                var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
                val state = CustomersViewModel.CustomersState(customers = customers)
                val selectedCustomers = customers.filter { it.id in selectedIds }
                val allSelected = selectedCustomers.size == customers.size

                androidx.compose.foundation.layout.Column {
                    CustomersList(
                        state = state,
                        listState = androidx.compose.foundation.lazy.rememberLazyListState(),
                        selectionMode = selectionMode,
                        selectedIds = selectedIds,
                        onToggleSelection = { customer ->
                            selectedIds = if (customer.id in selectedIds) {
                                selectedIds - customer.id
                            } else {
                                selectedIds + customer.id
                            }
                        },
                        onOpen = onOpen,
                        onAddCustomer = {},
                        onClearFilters = {}
                    )
                    if (selectionMode) {
                        CustomerBulkActionsBar(
                            visibleCount = customers.size,
                            selectedCount = selectedCustomers.size,
                            allSelected = allSelected,
                            onToggleSelectAll = {
                                selectedIds = if (allSelected) emptySet() else customers.map { it.id }.toSet()
                            },
                            onDelete = { onDelete(selectedCustomers) }
                        )
                    }
                }
            }
        }
    }

    @Test
    fun normalModeOpensDetailsWithoutSelectionControls() {
        val opened = mutableListOf<Long>()
        showScreen(initialSelectionMode = false, onOpen = { opened += it.id })

        composeRule.onNodeWithText("Asha").assertIsDisplayed()
        composeRule.onNodeWithText("Select customer").assertDoesNotExist()
        composeRule.onNodeWithText("Asha").performClick()

        assertEquals(listOf(1L), opened)
    }

    @Test
    fun selectionModeTogglesOneCustomerAndDeletesSelection() {
        val deleted = mutableListOf<Long>()
        showScreen(initialSelectionMode = true, onDelete = { deleted += it.map { c -> c.id } })

        composeRule.onAllNodesWithText("Select customer").assertCountEquals(2)
        composeRule.onNodeWithText("Delete").assertIsNotEnabled()
        composeRule.onAllNodesWithText("Select customer")[0].performClick()

        composeRule.onNodeWithText("Selected").assertIsDisplayed()
        composeRule.onNodeWithText("Delete (1)").assertIsEnabled().performClick()
        assertEquals(listOf(1L), deleted)
    }

    @Test
    fun selectAllDeletesEveryCustomerAndDeselectAllClearsSelection() {
        val deleted = mutableListOf<Long>()
        showScreen(initialSelectionMode = true, onDelete = { deleted += it.map { c -> c.id } })

        composeRule.onNodeWithText("Select all (2)").performClick()
        composeRule.onNodeWithText("Delete (2)").assertIsEnabled().performClick()
        assertEquals(listOf(1L, 2L), deleted)

        composeRule.onNodeWithText("Deselect all").performClick()
        composeRule.onNodeWithText("Delete").assertIsNotEnabled()
    }
}
