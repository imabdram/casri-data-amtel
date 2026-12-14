package com.amtel.autorecharge.presentation.unknown

import com.amtel.autorecharge.presentation.customers.AddEditCustomerForm
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.presentation.components.CasriAvatar
import com.amtel.autorecharge.presentation.components.CasriBanner
import com.amtel.autorecharge.presentation.components.CasriBannerTone
import com.amtel.autorecharge.presentation.components.CasriCard
import com.amtel.autorecharge.presentation.components.CasriEmptyState
import com.amtel.autorecharge.presentation.components.CasriPrimaryButton
import com.amtel.autorecharge.presentation.components.CasriScreenHeader
import com.amtel.autorecharge.presentation.format.formatDateTime
import com.amtel.autorecharge.presentation.format.formatMoney
import com.amtel.autorecharge.presentation.theme.CasriSpacing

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
        AddEditCustomerForm(
            customer = null,
            bundles = state.bundles,
            saveError = saveError,
            initialName = payment.senderName,
            initialPaymentNumber = payment.payingNumber,
            onDismiss = {
                selectedPayment = null
                viewModel.clearSaveError()
            },
            onSave = { customer ->
                viewModel.addCustomer(
                    payment = payment,
                    name = customer.name,
                    rechargeNumber = customer.rechargeNumber,
                    plan = customer.plan,
                    rechargeNow = false
                ) {
                    selectedPayment = null
                }
            },
            onSaveAndSend = { customer, amount ->
                viewModel.addCustomer(
                    payment = payment,
                    name = customer.name,
                    rechargeNumber = customer.rechargeNumber,
                    plan = customer.plan,
                    rechargeNow = true,
                    rechargeAmount = amount
                ) {
                    selectedPayment = null
                }
            },
            onClearError = viewModel::clearSaveError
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

