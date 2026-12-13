package com.amtel.autorecharge.presentation.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.TransactionStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(viewModel: TransactionsViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val formatter = SimpleDateFormat("dd/MM/yy HH:mm", Locale.getDefault())
    var manualSendFor by remember { mutableStateOf<TransactionEntity?>(null) }

    val filtered = when (state.filter) {
        TransactionsViewModel.TransactionFilter.ALL -> state.transactions
        TransactionsViewModel.TransactionFilter.CONFIRMED -> state.transactions.filter { it.status == TransactionStatus.CONFIRMED }
        TransactionsViewModel.TransactionFilter.PENDING -> state.transactions.filter { it.status == TransactionStatus.SENT || it.status == TransactionStatus.SENDING || it.status == TransactionStatus.QUEUED }
        TransactionsViewModel.TransactionFilter.FAILED -> state.transactions.filter { it.status == TransactionStatus.FAILED || it.status == TransactionStatus.INVALID_AMOUNT || it.status == TransactionStatus.DISMISSED }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Transactions") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TransactionsViewModel.TransactionFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = state.filter == filter,
                        onClick = { viewModel.setFilter(filter) },
                        label = { Text(filter.name) }
                    )
                }
            }

            LazyColumn {
                items(filtered, key = { it.id }) { tx ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(tx.customerName, style = MaterialTheme.typography.titleMedium)
                                StatusPill(tx.status.name)
                            }
                            Text("${tx.rechargeNumber} · ${tx.plan.name} · \$${tx.amount}")
                            Text(formatter.format(Date(tx.timestamp)), style = MaterialTheme.typography.labelSmall)
                            if (tx.status == TransactionStatus.FAILED) {
                                Row {
                                    TextButton(onClick = { viewModel.retry(tx.id) }) { Text("Retry") }
                                    TextButton(onClick = { viewModel.dismiss(tx.id) }) { Text("Dismiss") }
                                }
                            }
                            if (tx.status == TransactionStatus.INVALID_AMOUNT) {
                                Row {
                                    TextButton(onClick = { manualSendFor = tx }) { Text("Send Bundle") }
                                    TextButton(onClick = { viewModel.dismiss(tx.id) }) { Text("Dismiss") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    manualSendFor?.let { tx ->
        ModalBottomSheet(onDismissRequest = { manualSendFor = null }) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Send Bundle to ${tx.rechargeNumber}",
                    style = MaterialTheme.typography.headlineSmall
                )
                PlanType.entries.forEach { plan ->
                    val planBundles = state.bundles.filter { it.plan == plan }
                    if (planBundles.isNotEmpty()) {
                        Text(
                            plan.name,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                        planBundles.forEach { bundle ->
                            TextButton(
                                onClick = {
                                    viewModel.sendManualBundle(tx, plan, bundle.amount)
                                    manualSendFor = null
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
    }
}

@Composable
private fun StatusPill(status: String) {
    Text(
        text = status,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
    )
}
