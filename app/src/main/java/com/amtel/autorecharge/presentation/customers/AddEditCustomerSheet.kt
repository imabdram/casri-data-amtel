package com.amtel.autorecharge.presentation.customers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.data.local.entity.BundleEntity
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.ussd.PhoneNormalizer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditCustomerSheet(
    customer: CustomerEntity?,
    bundles: List<BundleEntity> = emptyList(),
    saveError: String? = null,
    onDismiss: () -> Unit,
    onSave: (CustomerEntity) -> Unit,
    onSaveAndSend: (CustomerEntity, Double) -> Unit = { _, _ -> },
    onClearError: () -> Unit = {}
) {
    var name by remember { mutableStateOf(customer?.name ?: "") }
    var payingNumber by remember { mutableStateOf(customer?.payingNumber ?: "") }
    var payingNumber2 by remember { mutableStateOf(customer?.payingNumber2 ?: "") }
    var rechargeNumber by remember { mutableStateOf(customer?.rechargeNumber ?: "") }
    var plan by remember { mutableStateOf(customer?.plan ?: PlanType.BULAAL) }
    var showSendOptions by remember { mutableStateOf(false) }

    val normalizedFirst = PhoneNormalizer.normalize(payingNumber)
    val normalizedSecond = PhoneNormalizer.normalize(payingNumber2)
    val duplicateNumbers = normalizedSecond.isNotBlank() && normalizedFirst == normalizedSecond
    val selectedPlanBundles = bundles.filter { it.plan == plan }
    val canSave = name.isNotBlank() &&
            payingNumber.isNotBlank() &&
            rechargeNumber.isNotBlank() &&
            !duplicateNumbers

    fun customerFromForm() = CustomerEntity(
        id = customer?.id ?: 0,
        name = name.trim(),
        payingNumber = payingNumber,
        payingNumber2 = payingNumber2.takeIf { it.isNotBlank() },
        rechargeNumber = rechargeNumber,
        plan = plan,
        isEnabled = customer?.isEnabled ?: true,
        createdAt = customer?.createdAt ?: System.currentTimeMillis()
    )

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (customer == null) "Add Customer" else "Edit Customer",
                style = MaterialTheme.typography.headlineSmall
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; onClearError() },
                label = { Text("Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = payingNumber,
                onValueChange = { payingNumber = it; onClearError() },
                label = { Text("Payment Number 1 (Golis / EVC / Zaad)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = payingNumber2,
                onValueChange = { payingNumber2 = it; onClearError() },
                label = { Text("Payment Number 2 (optional)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = rechargeNumber,
                onValueChange = { rechargeNumber = it; onClearError() },
                label = { Text("Amtel Number") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            PlanSelector(selected = plan, onSelect = { plan = it })

            if (duplicateNumbers) {
                Text(
                    text = "Payment Number 1 and Payment Number 2 must be different.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            saveError?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (showSendOptions) {
                Text("Choose a bundle to save and send", style = MaterialTheme.typography.labelLarge)
                if (selectedPlanBundles.isEmpty()) {
                    Text("No enabled bundles are available for this plan.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    selectedPlanBundles.forEach { bundle ->
                        OutlinedButton(
                            onClick = { onSaveAndSend(customerFromForm(), bundle.amount) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("$${bundle.amount} — ${bundle.label}")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onSave(customerFromForm()) },
                    enabled = canSave,
                    modifier = Modifier.weight(1f)
                ) { Text("Save") }
                Button(
                    onClick = { showSendOptions = true },
                    enabled = canSave && selectedPlanBundles.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) { Text("Save & Send") }
            }
        }
    }
}

@Composable
private fun PlanSelector(selected: PlanType, onSelect: (PlanType) -> Unit) {
    Column {
        Text("Plan", style = MaterialTheme.typography.labelMedium)
        PlanType.entries.chunked(2).forEach { rowPlans ->
            Row(modifier = Modifier.fillMaxWidth()) {
                rowPlans.forEach { plan ->
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected == plan,
                            onClick = { onSelect(plan) }
                        )
                        Text(planLabel(plan), style = MaterialTheme.typography.bodyMedium)
                    }
                }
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
