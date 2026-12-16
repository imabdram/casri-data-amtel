package com.amtel.autorecharge.presentation.transactions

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
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.amtel.autorecharge.data.local.entity.BundleEntity
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.model.TransactionListItem
import com.amtel.autorecharge.domain.model.BundleDefaults
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.presentation.components.CasriBanner
import com.amtel.autorecharge.presentation.components.CasriBannerTone
import com.amtel.autorecharge.presentation.components.CasriCard
import com.amtel.autorecharge.presentation.components.CasriEmptyState
import com.amtel.autorecharge.presentation.components.CasriErrorState
import com.amtel.autorecharge.presentation.components.CasriFilterPills
import com.amtel.autorecharge.presentation.components.CasriLoadingState
import com.amtel.autorecharge.presentation.components.CasriPrimaryButton
import com.amtel.autorecharge.presentation.components.CasriScreenHeader
import com.amtel.autorecharge.presentation.components.CasriSearchField
import com.amtel.autorecharge.presentation.components.CasriSecondaryButton
import com.amtel.autorecharge.presentation.components.CasriSegment
import com.amtel.autorecharge.presentation.components.CasriSegmentedControl
import com.amtel.autorecharge.presentation.components.CasriTextAction
import com.amtel.autorecharge.presentation.components.StatusBadge
import com.amtel.autorecharge.presentation.components.SyncPullToRefresh
import com.amtel.autorecharge.presentation.components.TransactionRow
import com.amtel.autorecharge.presentation.components.attention
import com.amtel.autorecharge.presentation.format.displayName
import com.amtel.autorecharge.domain.ussd.UssdFormatter
import com.amtel.autorecharge.presentation.format.displayWithCode
import com.amtel.autorecharge.presentation.format.bundleExpiryDurationMs
import com.amtel.autorecharge.presentation.format.formatDateTime
import com.amtel.autorecharge.presentation.format.formatRemainingBundleTime
import com.amtel.autorecharge.presentation.format.formatMoney
import com.amtel.autorecharge.presentation.theme.CasriSpacing
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(viewModel: TransactionsViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val transactions = viewModel.history.collectAsLazyPagingItems()

    var manualSendFor by remember { mutableStateOf<TransactionListItem?>(null) }
    var confirmAction by remember { mutableStateOf<ConfirmRecharge?>(null) }

    SyncPullToRefresh(state = syncState, onRefresh = viewModel::syncNow) {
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
                title = "Transactions",
                subtitle = if (state.todayCount == 0) {
                    "No confirmed recharges today"
                } else {
                    "Today: ${state.todayCount} recharges · ${formatMoney(state.todayTotal)}"
                }
            )

            Column(modifier = Modifier.padding(horizontal = CasriSpacing.Section)) {
                CasriSegmentedControl(
                    options = listOf(
                        CasriSegment(TransactionsViewModel.TransactionFilter.ALL, "All", state.counts.all),
                        CasriSegment(TransactionsViewModel.TransactionFilter.CONFIRMED, "Confirmed", state.counts.confirmed),
                        CasriSegment(TransactionsViewModel.TransactionFilter.PENDING, "Pending", state.counts.pending),
                        CasriSegment(TransactionsViewModel.TransactionFilter.FAILED, "Failed", state.counts.failed)
                    ),
                    selected = state.filter,
                    onSelect = viewModel::setFilter
                )
                Spacer(Modifier.height(CasriSpacing.Compact))
                CasriSearchField(
                    value = state.searchQuery,
                    onValueChange = viewModel::setSearchQuery,
                    placeholder = "Search by phone, name or transaction ID"
                )
                Spacer(Modifier.height(CasriSpacing.Tight))
                CasriFilterPills(
                    options = TransactionsViewModel.TransactionDateRange.entries.map {
                        CasriSegment(it, it.label)
                    },
                    selected = state.dateRange,
                    onSelect = viewModel::setDateRange
                )
                Spacer(Modifier.height(CasriSpacing.Tight))
            }

            Box(modifier = Modifier.fillMaxSize()) {
                val refresh = transactions.loadState.refresh
                when {
                    refresh is LoadState.Loading && transactions.itemCount == 0 ->
                        CasriLoadingState(message = "Loading transactions…")

                    refresh is LoadState.Error ->
                        CasriErrorState(
                            message = refresh.error.message ?: "Transaction history could not be loaded.",
                            onRetry = { transactions.retry() }
                        )

                    transactions.itemCount == 0 -> {
                        val filtersActive = state.searchQuery.isNotBlank() ||
                            state.filter != TransactionsViewModel.TransactionFilter.ALL ||
                            state.dateRange != TransactionsViewModel.TransactionDateRange.ALL
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CasriEmptyState(
                                icon = if (filtersActive) Icons.Default.Search
                                else Icons.AutoMirrored.Filled.List,
                                title = if (filtersActive) "No matching transactions" else "No transactions yet",
                                description = if (filtersActive) {
                                    "No transaction matches the current search and filters."
                                } else {
                                    "Incoming payments and recharges will appear here once they are detected."
                                },
                                actionLabel = if (filtersActive) "Clear filters" else null,
                                onAction = if (filtersActive) viewModel::clearFilters else null
                            )
                        }
                    }

                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = CasriSpacing.Section,
                            end = CasriSpacing.Section,
                            top = CasriSpacing.Micro,
                            bottom = CasriSpacing.Large
                        ),
                        verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
                    ) {
                        items(
                            count = transactions.itemCount,
                            key = { index -> transactions.peek(index)?.id ?: index.toLong() }
                        ) { index ->
                            val tx = transactions[index] ?: return@items
                            TransactionRow(
                                transaction = tx,
                                onClick = { viewModel.selectTransaction(tx.id) },
                                onRetry = if (tx.attention().canRetry) {
                                    {
                                        confirmAction = ConfirmRecharge(
                                            title = "Retry recharge?",
                                            message = "Queue ${formatMoney(tx.amount)} for ${tx.rechargeNumber} again?",
                                            confirmLabel = "Retry",
                                            onConfirm = { viewModel.retry(tx.id) }
                                        )
                                    }
                                } else {
                                    null
                                }
                            )
                        }
                        when (val append = transactions.loadState.append) {
                            is LoadState.Loading -> item(key = "append_loading") {
                                CasriLoadingState(message = "Loading more…")
                            }

                            is LoadState.Error -> item(key = "append_error") {
                                CasriErrorState(
                                    message = append.error.message ?: "Could not load more transactions.",
                                    onRetry = { transactions.retry() }
                                )
                            }

                            else -> item(key = "end_of_list") {
                                Text(
                                    text = "End of list",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = CasriSpacing.Compact)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }

    state.selectedTransaction?.let { transaction ->
        TransactionDetailsSheet(
            transaction = transaction,
            bundleLabel = state.bundles.firstOrNull {
                it.plan == transaction.plan && it.amount == transaction.amount
            }?.label ?: BundleDefaults.all.firstOrNull {
                it.plan == transaction.plan && it.amount == transaction.amount
            }?.label,
            onDismiss = viewModel::clearSelection,
            onRetry = {
                confirmAction = ConfirmRecharge(
                    title = "Retry recharge?",
                    message = "Queue ${formatMoney(transaction.amount)} for ${transaction.rechargeNumber} again?",
                    confirmLabel = "Retry",
                    onConfirm = {
                        viewModel.retry(transaction.id)
                        viewModel.clearSelection()
                    }
                )
            },
            onApprove = {
                confirmAction = ConfirmRecharge(
                    title = "Approve and send?",
                    message = "Send ${formatMoney(transaction.amount)} to ${transaction.rechargeNumber} now?",
                    confirmLabel = "Send",
                    onConfirm = {
                        viewModel.retry(transaction.id)
                        viewModel.clearSelection()
                    }
                )
            },
            onSendBundle = {
                val item = transaction.toListItem()
                manualSendFor = item
                viewModel.clearSelection()
            },
            onDismissTransaction = {
                viewModel.dismiss(transaction.id)
            }
        )
    }

    manualSendFor?.let { tx ->
        BundlePickerSheet(
            transaction = tx,
            bundles = state.bundles,
            onDismiss = { manualSendFor = null },
            onSelect = { plan, amount ->
                confirmAction = ConfirmRecharge(
                    title = "Send bundle?",
                    message = "Send ${formatMoney(amount)} ${plan.displayName()} to ${tx.rechargeNumber}? " +
                        "This queues a USSD recharge request.",
                    confirmLabel = "Send",
                    onConfirm = {
                        viewModel.sendManualBundle(tx, plan, amount)
                        manualSendFor = null
                    }
                )
            }
        )
    }

    confirmAction?.let { action ->
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            title = { Text(action.title) },
            text = { Text(action.message) },
            confirmButton = {
                TextButton(
                    onClick = {
                        action.onConfirm()
                        confirmAction = null
                    }
                ) { Text(action.confirmLabel) }
            },
            dismissButton = {
                TextButton(onClick = { confirmAction = null }) { Text("Cancel") }
            }
        )
    }
}

private data class ConfirmRecharge(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val onConfirm: () -> Unit
)

private fun TransactionEntity.toListItem(): TransactionListItem = TransactionListItem(
    id = id,
    customerId = customerId,
    customerName = customerName,
    payingNumber = payingNumber,
    rechargeNumber = rechargeNumber,
    amount = amount,
    plan = plan,
    status = status,
    timestamp = timestamp,
    errorMessage = errorMessage
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionDetailsSheet(
    transaction: TransactionEntity,
    bundleLabel: String?,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onApprove: () -> Unit,
    onSendBundle: () -> Unit,
    onDismissTransaction: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var now by remember(transaction.id) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(transaction.id, transaction.status) {
        if (transaction.status == TransactionStatus.CONFIRMED) {
            while (true) {
                delay(60_000)
                now = System.currentTimeMillis()
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CasriSpacing.Section)
                .padding(bottom = CasriSpacing.Large),
            verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(transaction.customerName, style = MaterialTheme.typography.titleLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Transaction ID: ${transaction.id}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            clipboardManager.setText(AnnotatedString(transaction.id.toString()))
                        }) {
                            Text("Copy")
                        }
                    }
                    Text(
                        formatDateTime(transaction.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(status = transaction.status)
            }

            Text(
                text = formatMoney(transaction.amount),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (transaction.status == TransactionStatus.MANUAL_REVIEW) {
                CasriBanner(
                    tone = CasriBannerTone.WARNING,
                    title = "Needs review",
                    message = transaction.errorMessage
                        ?: "This payment may duplicate a recent recharge. Approving queues a new recharge."
                )
            }
            if (transaction.status == TransactionStatus.FAILED ||
                transaction.status == TransactionStatus.INVALID_AMOUNT
            ) {
                CasriBanner(
                    tone = CasriBannerTone.ERROR,
                    title = "Recharge not completed",
                    message = transaction.errorMessage
                        ?: "The recharge could not be confirmed. Check the Amtel number and try again."
                )
            }

            CasriCard(contentPadding = PaddingValues(CasriSpacing.Screen)) {
                DetailLine("Amtel recharge number", transaction.rechargeNumber)
                DetailLine("Payment number", transaction.payingNumber)
                DetailLine("Plan", transaction.plan.displayWithCode())
                if (transaction.status == TransactionStatus.CONFIRMED) {
                    if (transaction.plan == PlanType.TANAAD_ZONE_1 ||
                        transaction.plan == PlanType.TANAAD_ZONE_2
                    ) {
                        DetailLine("Bundle expiry", "No expiry date")
                    } else {
                        val durationMs = bundleExpiryDurationMs(transaction.plan, bundleLabel)
                        if (durationMs != null) {
                            DetailLine(
                                "Time remaining",
                                formatRemainingBundleTime(transaction.timestamp + durationMs, now)
                            )
                        }
                    }
                }
                DetailLine(
                    "USSD code",
                    UssdFormatter.maskForDisplay(
                        transaction.plan,
                        transaction.rechargeNumber,
                        transaction.amount,
                        transaction.ussdCode
                    )
                )
                DetailLine("Provider", transaction.provider.uppercase())
                transaction.amtelConfirmationRef?.let { DetailLine("Confirmation reference", it) }
                DetailLine("Recorded", formatDateTime(transaction.receivedAt))
            }

            when (transaction.status) {
                TransactionStatus.FAILED -> {
                    CasriPrimaryButton(text = "Retry recharge", onClick = onRetry, modifier = Modifier.fillMaxWidth())
                    CasriTextAction(text = "Dismiss transaction", onClick = onDismissTransaction)
                }

                TransactionStatus.MANUAL_REVIEW -> {
                    CasriPrimaryButton(text = "Approve & Send", onClick = onApprove, modifier = Modifier.fillMaxWidth())
                    CasriTextAction(text = "Dismiss transaction", onClick = onDismissTransaction)
                }

                TransactionStatus.INVALID_AMOUNT -> {
                    CasriPrimaryButton(text = "Send bundle", onClick = onSendBundle, modifier = Modifier.fillMaxWidth())
                    CasriTextAction(text = "Dismiss transaction", onClick = onDismissTransaction)
                }

                else -> {
                    CasriSecondaryButton(text = "Close", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BundlePickerSheet(
    transaction: TransactionListItem,
    bundles: List<BundleEntity>,
    onDismiss: () -> Unit,
    onSelect: (PlanType, Double) -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CasriSpacing.Section)
                .padding(bottom = CasriSpacing.Large),
            verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
        ) {
            Text("Send bundle", style = MaterialTheme.typography.titleLarge)
            Text(
                "${transaction.rechargeNumber} · payment ${formatMoney(transaction.amount)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(CasriSpacing.Tight))
            PlanType.entries.forEach { plan ->
                val planBundles = bundles.filter { it.plan == plan }.sortedBy { it.amount }
                if (planBundles.isNotEmpty()) {
                    Text(
                        text = plan.displayWithCode(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = CasriSpacing.Tight)
                    )
                    planBundles.forEach { bundle ->
                        CasriCard(
                            onClick = { onSelect(plan, bundle.amount) },
                            contentPadding = PaddingValues(CasriSpacing.Compact)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = formatMoney(bundle.amount),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(CasriSpacing.Compact))
                                Text(bundle.label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text = value, style = MaterialTheme.typography.bodyLarge)
    }
}
