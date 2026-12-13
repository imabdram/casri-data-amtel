package com.amtel.autorecharge.presentation.customers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amtel.autorecharge.data.local.entity.CustomerEntity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersScreen(viewModel: CustomersViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saveError by viewModel.saveError.collectAsStateWithLifecycle()
    var showSheet by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Customers") },
                actions = {
                    TabRow(selectedTabIndex = state.selectedTab, modifier = Modifier.fillMaxWidth(0.6f)) {
                        Tab(selected = state.selectedTab == 0, onClick = { viewModel.setTab(0) }) { Text("Customers") }
                        Tab(selected = state.selectedTab == 1, onClick = { viewModel.setTab(1) }) { Text("Ignored") }
                    }
                }
            )
        },
        floatingActionButton = {
            if (state.selectedTab == 0) {
                FloatingActionButton(onClick = { editingCustomer = null; showSheet = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Add customer")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            when (state.selectedTab) {
                0 -> CustomersTab(
                    customers = state.customers,
                    bundles = state.bundles,
                    searchQuery = state.searchQuery,
                    onSearchChange = viewModel::setSearchQuery,
                    onEdit = { editingCustomer = it; showSheet = true },
                    onToggle = viewModel::toggleEnabled,
                    onDelete = viewModel::deleteCustomer,
                    onRecharge = viewModel::manualRecharge
                )

                1 -> IgnoredNumbersTab(
                    ignoredNumbers = state.ignoredNumbers,
                    onUnignore = viewModel::unignore
                )
            }
        }
    }

    if (showSheet) {
        AddEditCustomerSheet(
            customer = editingCustomer,
            bundles = state.bundles,
            saveError = saveError,
            onDismiss = {
                showSheet = false
                viewModel.clearSaveError()
            },
            onSave = {
                viewModel.saveCustomer(it) { showSheet = false }
            },
            onSaveAndSend = { customer, amount ->
                viewModel.saveCustomerAndSend(customer, amount) { showSheet = false }
            },
            onClearError = viewModel::clearSaveError
        )
    }
}

@Composable
private fun CustomersTab(
    customers: List<CustomerEntity>,
    bundles: List<com.amtel.autorecharge.data.local.entity.BundleEntity>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onEdit: (CustomerEntity) -> Unit,
    onToggle: (CustomerEntity) -> Unit,
    onDelete: (CustomerEntity) -> Unit,
    onRecharge: (CustomerEntity, Double) -> Unit
) {
    val bundlesByPlan = remember(bundles) { bundles.groupBy { it.plan } }
    Column {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            label = { Text("Search") },
            modifier = Modifier.fillMaxWidth()
        )
        LazyColumn {
            items(customers, key = { it.id }) { customer ->
                CustomerCard(
                    customer = customer,
                    bundles = bundlesByPlan[customer.plan].orEmpty(),
                    onEdit = { onEdit(customer) },
                    onToggle = { onToggle(customer) },
                    onDelete = { onDelete(customer) },
                    onRecharge = { onRecharge(customer, it) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerCard(
    customer: CustomerEntity,
    bundles: List<com.amtel.autorecharge.data.local.entity.BundleEntity>,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onRecharge: (Double) -> Unit
) {
    var showBundles by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(customer.name, style = MaterialTheme.typography.titleMedium)
                    Text("${customer.rechargeNumber} · ${customer.plan.name}")
                }
                Switch(checked = customer.isEnabled, onCheckedChange = { onToggle() })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onEdit) { Text("Edit") }
                TextButton(onClick = onDelete) { Text("Delete") }
                TextButton(onClick = { showBundles = true }) { Text("Recharge") }
            }
        }
    }

    if (showBundles) {
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { showBundles = false }
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Recharge ${customer.rechargeNumber}",
                    style = MaterialTheme.typography.headlineSmall
                )
                bundles.forEach { bundle ->
                    TextButton(
                        onClick = {
                            onRecharge(bundle.amount)
                            showBundles = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("\$${bundle.amount} — ${bundle.label}")
                    }
                }
            }
        }
    }
}
