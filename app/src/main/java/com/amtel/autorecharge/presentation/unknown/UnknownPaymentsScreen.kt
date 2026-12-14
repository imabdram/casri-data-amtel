package com.amtel.autorecharge.presentation.unknown

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.presentation.components.CasriAvatar
import com.amtel.autorecharge.presentation.components.CasriBanner
import com.amtel.autorecharge.presentation.components.CasriBannerTone
import com.amtel.autorecharge.presentation.components.CasriCard
import com.amtel.autorecharge.presentation.components.CasriEmptyState
import com.amtel.autorecharge.presentation.components.CasriPrimaryButton
import com.amtel.autorecharge.presentation.components.CasriScreenHeader
import com.amtel.autorecharge.presentation.components.CasriSecondaryButton
import com.amtel.autorecharge.presentation.format.displayName
import com.amtel.autorecharge.presentation.format.formatDateTime
import com.amtel.autorecharge.presentation.format.formatMoney
import com.amtel.autorecharge.presentation.theme.CasriSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnknownPaymentsScreen(viewModel: UnknownPaymentsViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saveError by viewModel.saveError.collectAsStateWithLifecycle()
    var selectedPayment by remember { mutableStateOf<UnknownPaymentEntity?>(null) }
    var ignoreCandidate by remember { mutableStateOf<UnknownPaymentEntity?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding()
        ) {
            CasriScreenHeader(
                title = "Unknown payments",
                subtitle = if (state.payments.isEmpty()) {
                    "Nothing needs attention"
                } else {
                    "${state.payments.size} payment(s) not matched to a customer"
                }
            )

            if (state.payments.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CasriEmptyState(
                        icon = Icons.Default.Warning,
                        title = "No unknown payments",
                        description = "Payments that cannot be matched to a customer appear here."
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = CasriSpacing.Section,
                        end = CasriSpacing.Section,
                        bottom = CasriSpacing.Large
                    ),
                    verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)
                ) {
                    items(state.payments, key = { it.id }) { payment ->
                        UnknownPaymentCard(
                            payment = payment,
                            onAddCustomer = { selectedPayment = payment },
                            onDismiss = { viewModel.dismiss(payment) },
                            onIgnore = { ignoreCandidate = payment }
                        )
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

    ignoreCandidate?.let { payment ->
        AlertDialog(
            onDismissRequest = { ignoreCandidate = null },
            title = { Text("Ignore this number?") },
            text = {
                Text(
                    "Payments from ${payment.payingNumber} will be ignored and no longer matched to " +
                        "a customer. You can undo this later in Customers → Ignored."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.ignore(payment)
                        ignoreCandidate = null
                    }
                ) { Text("Ignore", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { ignoreCandidate = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun UnknownPaymentCard(
    payment: UnknownPaymentEntity,
    onAddCustomer: () -> Unit,
    onDismiss: () -> Unit,
    onIgnore: () -> Unit
) {
    CasriCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CasriAvatar(name = payment.senderName)
            Spacer(Modifier.width(CasriSpacing.Compact))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = payment.senderName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = payment.payingNumber,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatDateTime(payment.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = formatMoney(payment.amount),
                style = MaterialTheme.typography.titleLarge
            )
        }
        CasriBanner(
            tone = CasriBannerTone.INFO,
            message = "This payment was not matched to a customer. Add the customer to record it and recharge safely.",
            modifier = Modifier.padding(top = CasriSpacing.Compact)
        )
        CasriPrimaryButton(
            text = "Add customer",
            onClick = onAddCustomer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = CasriSpacing.Compact)
        )
        Row(
            modifier = Modifier.padding(top = CasriSpacing.Micro),
            horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
        ) {
            TextButton(onClick = onDismiss) { Text("Dismiss") }
            TextButton(onClick = onIgnore) { Text("Ignore number") }
        }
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CasriSpacing.Section)
                .padding(bottom = CasriSpacing.Large),
            verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)
        ) {
            Text("Add customer", style = MaterialTheme.typography.titleLarge)
            Text(
                "Payment ${formatMoney(payment.amount)} from ${payment.payingNumber}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Customer name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = payment.payingNumber,
                onValueChange = {},
                label = { Text("Payment number") },
                readOnly = true,
                supportingText = { Text("Taken from the unmatched payment.") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = rechargeNumber,
                onValueChange = { rechargeNumber = it },
                label = { Text("Amtel recharge number *") },
                singleLine = true,
                supportingText = { Text("The Amtel number that receives the data bundle.") },
                modifier = Modifier.fillMaxWidth()
            )

            saveError?.let {
                CasriBanner(tone = CasriBannerTone.ERROR, message = it)
            }

            Text("Plan *", style = MaterialTheme.typography.titleSmall)
            PlanType.entries.forEach { option ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = plan == option, onClick = { plan = option })
                    Spacer(Modifier.width(CasriSpacing.Tight))
                    Text(option.displayName(), style = MaterialTheme.typography.bodyLarge)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = rechargeNow, onCheckedChange = { rechargeNow = it })
                Spacer(Modifier.width(CasriSpacing.Tight))
                Column {
                    Text("Recharge now", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Off by default. Sends a USSD recharge after saving.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            CasriPrimaryButton(
                text = "Save customer",
                onClick = { onSave(name, rechargeNumber, plan, rechargeNow) },
                enabled = name.isNotBlank() && rechargeNumber.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            )
            CasriSecondaryButton(
                text = "Cancel",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
