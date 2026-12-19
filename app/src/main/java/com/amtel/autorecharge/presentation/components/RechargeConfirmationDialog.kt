package com.amtel.autorecharge.presentation.components

import android.view.HapticFeedbackConstants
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.R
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
    val view = LocalView.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.recharge_confirm_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(R.string.recharge_confirm_body),
                    style = MaterialTheme.typography.bodyMedium
                )
                DetailRow(stringResource(R.string.recharge_confirm_customer, customerName))
                DetailRow(stringResource(R.string.recharge_confirm_amtel_number, rechargeNumber))
                DetailRow(stringResource(R.string.recharge_confirm_plan, plan.displayName()))
                DetailRow(stringResource(R.string.recharge_confirm_amount, formatMoney(amount)))
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!confirmed) {
                        confirmed = true
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onConfirm()
                    }
                }
            ) { Text(stringResource(R.string.recharge_confirm_send)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

@Composable
private fun DetailRow(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium
    )
}
