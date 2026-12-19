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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.presentation.components.CasriCard
import com.amtel.autorecharge.presentation.components.CasriEmptyState
import com.amtel.autorecharge.presentation.components.CasriPrimaryButton
import com.amtel.autorecharge.presentation.components.CasriSegment
import com.amtel.autorecharge.presentation.components.CasriSegmentedControl
import com.amtel.autorecharge.presentation.components.CasriScreenHeader
import com.amtel.autorecharge.presentation.components.NumberActions
import com.amtel.autorecharge.presentation.customers.AddEditCustomerForm
import com.amtel.autorecharge.presentation.format.RelativeDayGroup
import com.amtel.autorecharge.presentation.format.formatMoney
import com.amtel.autorecharge.presentation.format.formatRelativeTime
import com.amtel.autorecharge.presentation.format.relativeDayGroup
import com.amtel.autorecharge.presentation.format.startOfDay
import com.amtel.autorecharge.presentation.theme.CasriSpacing

internal enum class UnknownPaymentFilter {
    TODAY,
    ALL
}

@Composable
fun UnknownPaymentsScreen(viewModel: UnknownPaymentsViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saveError by viewModel.saveError.collectAsStateWithLifecycle()
    var selectedPayment by remember { mutableStateOf<UnknownPaymentEntity?>(null) }
    var ignoreCandidate by remember { mutableStateOf<UnknownPaymentEntity?>(null) }
    // Single source of truth for the Today/All filter, shared by the header and the list.
    var selectedFilter by remember { mutableStateOf(UnknownPaymentFilter.TODAY) }
    val now = remember { System.currentTimeMillis() }
    val todayCount = state.payments.count { it.timestamp >= startOfDay(now) }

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
                subtitle = unknownPaymentsSubtitle(
                    allCount = state.payments.size,
                    todayCount = todayCount,
                    filter = selectedFilter
                )
            )

            UnknownPaymentsList(
                payments = state.payments,
                selectedFilter = selectedFilter,
                onFilterChange = { selectedFilter = it },
                now = now,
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
        IgnoreNumberDialog(
            payment = payment,
            onConfirm = {
                viewModel.ignore(payment)
                ignoreCandidate = null
            },
            onDismiss = { ignoreCandidate = null }
        )
    }
}

/** Header subtitle for the currently selected filter. */
internal fun unknownPaymentsSubtitle(
    allCount: Int,
    todayCount: Int,
    filter: UnknownPaymentFilter
): String {
    if (allCount == 0) return "Nothing needs attention"
    val count = if (filter == UnknownPaymentFilter.TODAY) todayCount else allCount
    if (filter == UnknownPaymentFilter.TODAY && count == 0) {
        return "No payments need review today"
    }
    val suffix = if (filter == UnknownPaymentFilter.TODAY) " today" else ""
    return if (count == 1) {
        "1 payment needs review$suffix"
    } else {
        "$count payments need review$suffix"
    }
}

@Composable
internal fun UnknownPaymentsList(
    payments: List<UnknownPaymentEntity>,
    onAddCustomer: (UnknownPaymentEntity) -> Unit,
    onDismiss: (UnknownPaymentEntity) -> Unit,
    onIgnore: (UnknownPaymentEntity) -> Unit,
    selectedFilter: UnknownPaymentFilter = UnknownPaymentFilter.TODAY,
    onFilterChange: (UnknownPaymentFilter) -> Unit = {},
    now: Long = System.currentTimeMillis()
) {
    val startOfToday = startOfDay(now)
    val todayPayments = payments.filter { it.timestamp >= startOfToday }
    val visiblePayments = when (selectedFilter) {
        UnknownPaymentFilter.TODAY -> todayPayments
        UnknownPaymentFilter.ALL -> payments
    }

    Column(modifier = Modifier.fillMaxSize()) {
        CasriSegmentedControl(
            options = listOf(
                CasriSegment(UnknownPaymentFilter.TODAY, "Today (${todayPayments.size})"),
                CasriSegment(UnknownPaymentFilter.ALL, "All (${payments.size})")
            ),
            selected = selectedFilter,
            onSelect = onFilterChange,
            modifier = Modifier.padding(horizontal = CasriSpacing.Section)
        )

        if (visiblePayments.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (payments.isEmpty()) {
                    CasriEmptyState(
                        icon = Icons.Default.Warning,
                        title = "No unknown payments",
                        description = "Payments that cannot be matched to a customer appear here."
                    )
                } else {
                    CasriEmptyState(
                        icon = Icons.Default.Warning,
                        title = "No payments today",
                        description = "Older unknown payments are waiting in All.",
                        actionLabel = "Show all",
                        onAction = { onFilterChange(UnknownPaymentFilter.ALL) }
                    )
                }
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
                if (selectedFilter == UnknownPaymentFilter.ALL) {
                    RelativeDayGroup.entries.forEach { group ->
                        val grouped = visiblePayments.filter {
                            relativeDayGroup(it.timestamp, now) == group
                        }
                        if (grouped.isNotEmpty()) {
                            item(key = "group_${group.name}") {
                                Text(
                                    text = group.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(
                                        top = CasriSpacing.Micro,
                                        bottom = CasriSpacing.Micro
                                    )
                                )
                            }
                            items(grouped, key = { it.id }) { payment ->
                                UnknownPaymentCard(
                                    payment = payment,
                                    now = now,
                                    onAddCustomer = { onAddCustomer(payment) },
                                    onDismiss = { onDismiss(payment) },
                                    onIgnore = { onIgnore(payment) }
                                )
                            }
                        }
                    }
                } else {
                    items(visiblePayments, key = { it.id }) { payment ->
                        UnknownPaymentCard(
                            payment = payment,
                            now = now,
                            onAddCustomer = { onAddCustomer(payment) },
                            onDismiss = { onDismiss(payment) },
                            onIgnore = { onIgnore(payment) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun IgnoreNumberDialog(
    payment: UnknownPaymentEntity,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ignore future payments from this number?") },
        text = {
            Text(
                "Payments from ${payment.payingNumber} will no longer appear for review. " +
                    "You can undo this later in Customers → Ignored."
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Ignore number", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun UnknownPaymentCard(
    payment: UnknownPaymentEntity,
    now: Long,
    onAddCustomer: () -> Unit,
    onDismiss: () -> Unit,
    onIgnore: () -> Unit
) {
    CasriCard(contentPadding = PaddingValues(CasriSpacing.Compact)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formatRelativeTime(payment.timestamp, now),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = payment.senderName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = CasriSpacing.Micro)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = payment.payingNumber,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = CasriSpacing.Micro)
                    )
                    NumberActions(
                        value = payment.payingNumber,
                        copyDescription = "Copy payment number"
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatMoney(payment.amount),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.padding(start = CasriSpacing.Compact)
                )
                Text(
                    text = paymentSourceLabel(payment.provider, payment.rawSms),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.padding(start = CasriSpacing.Compact)
                )
            }
        }
        CasriPrimaryButton(
            text = "Add customer",
            onClick = onAddCustomer,
            compact = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = CasriSpacing.Tight)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = CasriSpacing.Tight),
            horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
        ) {
            OutlinedButton(
                onClick = onIgnore,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.weight(0.3f)
            ) { Text("Ignore") }
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.weight(0.7f)
            ) { Text("Dismiss") }
        }
    }
}

private fun paymentSourceLabel(provider: String, rawSms: String): String = when {
    provider.equals("MYCASH", ignoreCase = true) -> "MyCash"
    provider.equals("EVC", ignoreCase = true) -> "EVCPLUS"
    provider.equals("SAHAL", ignoreCase = true) && rawSms.contains("ZAAD", ignoreCase = true) -> "Zaad"
    provider.equals("SAHAL", ignoreCase = true) -> "Sahal"
    else -> provider
}
