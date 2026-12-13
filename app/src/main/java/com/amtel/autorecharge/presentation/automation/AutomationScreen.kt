package com.amtel.autorecharge.presentation.automation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutomationScreen(viewModel: AutomationViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val formatter = SimpleDateFormat("dd/MM/yy HH:mm", Locale.getDefault())

    Scaffold(
        topBar = { TopAppBar(title = { Text("Automation") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatusCard(title = "SMS Listener", value = if (state.smsListenerActive) "Active" else "Inactive")
            StatusCard(title = "USSD Executor", value = state.ussdStatus)
            StatusCard(title = "Selected SIM", value = if (state.subscriptionId >= 0) "SIM ${state.subscriptionId}" else "Not set")
            StatusCard(title = "Queue Length", value = "${state.queueLength}")

            state.lastSuccessfulRecharge?.let { tx ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Last Successful Recharge", style = MaterialTheme.typography.labelLarge)
                        Text("${tx.customerName} · \$${tx.amount}", style = MaterialTheme.typography.bodyLarge)
                        Text(formatter.format(Date(tx.timestamp)), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusCard(title: String, value: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
