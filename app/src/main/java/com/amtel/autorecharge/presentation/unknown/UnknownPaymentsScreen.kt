package com.amtel.autorecharge.presentation.unknown

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.domain.model.PlanType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnknownPaymentsScreen(viewModel: UnknownPaymentsViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saveError by viewModel.saveError.collectAsStateWithLifecycle()
    var selectedPayment by remember { mutableStateOf<UnknownPaymentEntity?>(null) }
    val formatter = SimpleDateFormat("dd/MM/yy HH:mm", Locale.getDefault())

    Scaffold(
        topBar = { TopAppBar(title = { Text("Unknown Payments") }) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            items(state.payments, key = { it.id }) { payment ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(payment.senderName, style = MaterialTheme.typography.titleMedium)
                        Text("${payment.payingNumber} · \$${payment.amount}")
                        Text(formatter.format(Date(payment.timestamp)), style = MaterialTheme.typography.labelSmall)
                        Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { selectedPayment = payment }) { Text("Add Customer") }
                            TextButton(onClick = { viewModel.dismiss(payment) }) { Text("Dismiss") }
                            TextButton(onClick = { viewModel.ignore(payment) }) { Text("Ignore") }
                        }
                    }
                }
            }
        }
    }

    selectedPayment?.let { payment ->
        AddCustomerSheet(
            payment = payment,
            saveError = saveError,
            onDismiss = {
                selectedPayment = null
                viewModel.clearSaveError()
            },
            onSave = { name, rechargeNumber, plan, rechargeNow ->
                viewModel.addCustomer(payment, name, rechargeNumber, plan, rechargeNow) {
                    selectedPayment = null
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddCustomerSheet(
    payment: UnknownPaymentEntity,
    saveError: String? = null,
    onDismiss: () -> Unit,
    onSave: (String, String, PlanType, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(payment.senderName) }
    var rechargeNumber by remember {
        mutableStateOf(if (payment.payingNumber.startsWith("71")) payment.payingNumber else "")
    }
    var plan by remember { mutableStateOf(PlanType.BULAAL) }
    var rechargeNow by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text("Add Customer", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = payment.payingNumber,
                onValueChange = {},
                label = { Text("Paying Number") },
                readOnly = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = rechargeNumber,
                onValueChange = { rechargeNumber = it },
                label = { Text("Amtel Number") },
                modifier = Modifier.fillMaxWidth()
            )
            saveError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            PlanSelector(selected = plan, onSelect = { plan = it })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = rechargeNow, onCheckedChange = { rechargeNow = it })
                Text("Add & Recharge Now")
            }
            TextButton(
                onClick = { onSave(name, rechargeNumber, plan, rechargeNow) },
                modifier = Modifier.fillMaxWidth(),
                enabled = name.isNotBlank() && rechargeNumber.isNotBlank()
            ) {
                Text("Save")
            }
        }
    }
}

@Composable
private fun PlanSelector(selected: PlanType, onSelect: (PlanType) -> Unit) {
    Column {
        Text("Plan", style = MaterialTheme.typography.labelMedium)
        PlanType.entries.forEach { plan ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.RadioButton(
                    selected = selected == plan,
                    onClick = { onSelect(plan) }
                )
                Text(planLabel(plan))
            }
        }
    }
}

private fun planLabel(plan: PlanType): String = when (plan) {
    PlanType.BULAAL -> "Bulaal (*918#)"
    PlanType.BULAAL_LITE -> "Bulaal Lite (*919#)"
    PlanType.TANAAD_ZONE_1 -> "Tanaad Zone 1 (*914#)"
    PlanType.TANAAD_ZONE_2 -> "Tanaad Zone 2 (*970#)"
}
