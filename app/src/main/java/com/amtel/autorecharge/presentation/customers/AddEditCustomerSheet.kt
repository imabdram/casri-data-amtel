package com.amtel.autorecharge.presentation.customers

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.domain.model.PlanType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditCustomerSheet(
    customer: CustomerEntity?,
    onDismiss: () -> Unit,
    onSave: (CustomerEntity) -> Unit
) {
    var name by remember { mutableStateOf(customer?.name ?: "") }
    var payingNumber by remember { mutableStateOf(customer?.payingNumber ?: "") }
    var payingNumber2 by remember { mutableStateOf(customer?.payingNumber2 ?: "") }
    var rechargeNumber by remember { mutableStateOf(customer?.rechargeNumber ?: "") }
    var plan by remember { mutableStateOf(customer?.plan ?: PlanType.BULAAL) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = if (customer == null) "Add Customer" else "Edit Customer",
                style = androidx.compose.material3.MaterialTheme.typography.headlineSmall
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = payingNumber,
                onValueChange = { payingNumber = it },
                label = { Text("Paying Number") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = payingNumber2,
                onValueChange = { payingNumber2 = it },
                label = { Text("Secondary Paying Number (optional)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = rechargeNumber,
                onValueChange = { rechargeNumber = it },
                label = { Text("Recharge Number") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )
            PlanSelector(selected = plan, onSelect = { plan = it })
            Button(
                onClick = {
                    onSave(
                        CustomerEntity(
                            id = customer?.id ?: 0,
                            name = name,
                            payingNumber = payingNumber,
                            payingNumber2 = payingNumber2.takeIf { it.isNotBlank() },
                            rechargeNumber = rechargeNumber,
                            plan = plan
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = name.isNotBlank() && payingNumber.isNotBlank() && rechargeNumber.isNotBlank()
            ) {
                Text("Save")
            }
        }
    }
}

@Composable
private fun PlanSelector(selected: PlanType, onSelect: (PlanType) -> Unit) {
    Column {
        Text("Plan", style = androidx.compose.material3.MaterialTheme.typography.labelMedium)
        PlanType.entries.forEach { plan ->
            androidx.compose.foundation.layout.Row(
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                androidx.compose.material3.RadioButton(
                    selected = selected == plan,
                    onClick = { onSelect(plan) }
                )
                Text(plan.name)
            }
        }
    }
}
