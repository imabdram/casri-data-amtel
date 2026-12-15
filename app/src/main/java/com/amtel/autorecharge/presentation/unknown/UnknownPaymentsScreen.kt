package com.amtel.autorecharge.presentation.unknown

import com.amtel.autorecharge.presentation.customers.AddEditCustomerForm
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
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
import com.amtel.autorecharge.presentation.components.CasriBanner
import com.amtel.autorecharge.presentation.components.CasriBannerTone
import com.amtel.autorecharge.presentation.components.CasriCard
import com.amtel.autorecharge.presentation.components.CasriEmptyState
import com.amtel.autorecharge.presentation.components.CasriPrimaryButton
import com.amtel.autorecharge.presentation.components.CasriSegment
import com.amtel.autorecharge.presentation.components.CasriSegmentedControl
import com.amtel.autorecharge.presentation.components.CasriScreenHeader
import com.amtel.autorecharge.presentation.format.formatDateTime
import com.amtel.autorecharge.presentation.format.formatMoney
import com.amtel.autorecharge.presentation.theme.CasriSpacing
import java.util.Calendar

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

            UnknownPaymentsList(
                payments = state.payments,
                onAddCustomer = { selectedPayment = it },
                onDismiss = viewModel::dismiss,
                onIgnore = { ignoreCandidate = it }
            )
        }
    }

    selectedPayment?.let { payment ->
        AddEditCustomerForm(
            customer = null,
            bundles = state.bundles,
            saveError = saveError,
            onCheckPaymentNumberDuplicate = viewModel::isPaymentNumberDuplicate,
            onCheckAmtelNumberDuplicate = viewModel::isAmtelNumberDuplicate,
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
internal fun UnknownPaymentsList(
    payments: List<UnknownPaymentEntity>,
    onAddCustomer: (UnknownPaymentEntity) -> Unit,
    onDismiss: (UnknownPaymentEntity) -> Unit,
    onIgnore: (UnknownPaymentEntity) -> Unit
) {
    var selectedFilter by remember { mutableStateOf(UnknownPaymentFilter.TODAY) }
    val visiblePayments = remember(payments, selectedFilter) {
        when (selectedFilter) {
            UnknownPaymentFilter.TODAY -> {
                val startOfDay = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                payments.filter { it.timestamp >= startOfDay }
            }
            UnknownPaymentFilter.ALL -> payments
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        CasriSegmentedControl(
            options = listOf(
                CasriSegment(UnknownPaymentFilter.TODAY, "Today"),
                CasriSegment(UnknownPaymentFilter.ALL, "All")
            ),
            selected = selectedFilter,
            onSelect = { selectedFilter = it },
            modifier = Modifier.padding(horizontal = CasriSpacing.Section)
        )

        if (visiblePayments.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CasriEmptyState(
                    icon = Icons.Default.Warning,
                    title = if (payments.isEmpty()) "No unknown payments" else "No payments today",
                    description = if (payments.isEmpty()) {
                        "Payments that cannot be matched to a customer appear here."
                    } else {
                        "Switch to All to see older unknown payments."
                    }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = CasriSpacing.Section,
                    end = CasriSpacing.Section,
                    top = CasriSpacing.Compact,
                    bottom = CasriSpacing.Large
                ),
                verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)
            ) {
                items(visiblePayments, key = { it.id }) { payment ->
                    UnknownPaymentCard(
                        payment = payment,
                        onAddCustomer = { onAddCustomer(payment) },
                        onDismiss = { onDismiss(payment) },
                        onIgnore = { onIgnore(payment) }
                    )
                }
            }
        }
    }
}

private enum class UnknownPaymentFilter {
    TODAY,
    ALL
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = payment.senderName,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = payment.payingNumber,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = formatMoney(payment.amount),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = "Received ${formatDateTime(payment.timestamp)}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = CasriSpacing.Tight)
        )
        CasriPrimaryButton(
            text = "Add customer",
            onClick = onAddCustomer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = CasriSpacing.Tight)
        )
        Row(
            modifier = Modifier.padding(top = CasriSpacing.Micro),
            horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
        ) {
            TextButton(onClick = onIgnore) { Text("Ignore number") }
            TextButton(onClick = onDismiss) { Text("Dismiss") }
        }
    }
}

