package com.amtel.autorecharge.presentation.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onOpenUnknownPayments: () -> Unit,
    onOpenCustomers: () -> Unit,
    onOpenTransactions: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("casri data amtel") },
                actions = {
                    Switch(
                        checked = state.masterSwitchOn,
                        onCheckedChange = viewModel::setMasterSwitch,
                        modifier = Modifier.padding(end = 16.dp)
                    )
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Amtel EVC Balance", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = state.evcBalance?.let { "\$%.2f".format(it) } ?: "—",
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                StatCard(title = "Today", value = "${state.todayRecharges}", sub = "\$%.2f".format(state.todayTotal))
                StatCard(title = "Pending", value = "${state.pendingCount}")
                StatCard(title = "Failed", value = "${state.failedCount}")
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = onOpenUnknownPayments,
                    label = { Text("Unknown (${state.unknownPaymentsCount})") },
                    leadingIcon = { Icon(Icons.Default.Warning, null) }
                )
                AssistChip(
                    onClick = onOpenCustomers,
                    label = { Text("Customers") },
                    leadingIcon = { Icon(Icons.Default.Person, null) }
                )
                AssistChip(
                    onClick = onOpenTransactions,
                    label = { Text("Transactions") }
                )
            }
        }
    }
}

@Composable
private fun StatCard(title: String, value: String, sub: String? = null) {
    Card(modifier = Modifier.width(100.dp)) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, style = MaterialTheme.typography.labelSmall)
            Text(value, style = MaterialTheme.typography.headlineSmall)
            sub?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
        }
    }
}
