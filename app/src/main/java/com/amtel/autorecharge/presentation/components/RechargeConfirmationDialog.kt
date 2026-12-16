package com.amtel.autorecharge.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.presentation.format.displayName
import com.amtel.autorecharge.presentation.format.formatMoney

/**
 * Final confirmation before a manual recharge queues a USSD request.
 *
 * Confirm is guarded so rapid double taps can still only invoke [onConfirm] once, and dismissing
 * the dialog (Cancel, back, or outside tap) only invokes [onDismiss] and never queues anything.
 */
@Composable
fun RechargeConfirmationDialog(
    customerName: String,
    rechargeNumber: String,
    plan: PlanType,
    amount: Double,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var confirmed by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Confirm recharge") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Review all details before sending. This queues a USSD recharge request.",
                    style = MaterialTheme.typography.bodyMedium
                )
                DetailRow("Customer", customerName)
                DetailRow("Amtel number", rechargeNumber)
                DetailRow("Plan", plan.displayName())
                DetailRow("Amount", formatMoney(amount))
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!confirmed) {
                        confirmed = true
                        onConfirm()
                    }
                }
            ) { Text("Send recharge") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Text(
        text = "$label: $value",
        style = MaterialTheme.typography.bodyMedium
    )
}
