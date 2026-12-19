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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.amtel.autorecharge.data.local.entity.BundleEntity
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.model.TransactionListItem
import com.amtel.autorecharge.R
import com.amtel.autorecharge.domain.model.BundleDefaults
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.domain.sync.CustomerSyncRefreshPolicy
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
import com.amtel.autorecharge.presentation.components.CopyValueButton
import com.amtel.autorecharge.presentation.components.NumberActions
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
import com.amtel.autorecharge.presentation.theme.CasriTheme
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(viewModel: TransactionsViewModel, reselectSignal: Long = 0L) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val transactions = viewModel.history.collectAsLazyPagingItems()
    val listState = rememberLazyListState()
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current

    // Tapping the Transactions tab again returns the list to its head. The handled value is
    // saved so returning to the tab later does not scroll again on its own.
    var handledReselect by rememberSaveable { mutableLongStateOf(0L) }
    LaunchedEffect(reselectSignal, transactions.itemCount) {
        if (reselectSignal > handledReselect && transactions.itemCount > 0) {
            handledReselect = reselectSignal
            listState.animateScrollToItem(0)
        }
    }

    // Bounded foreground refresh, same policy as Customers: only while visible and stale.
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            while (true) {
                viewModel.refreshIfStale()
                delay(CustomerSyncRefreshPolicy.ACTIVE_REFRESH_INTERVAL_MS)
            }
        }
    }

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
                title = stringResource(R.string.transactions_title),
                subtitle = if (state.todayCount == 0) {
                    stringResource(R.string.transactions_subtitle_none)
                } else {
                    stringResource(
                        R.string.transactions_subtitle_today,
                        state.todayCount,
                        formatMoney(state.todayTotal)
                    )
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
                    placeholder = stringResource(R.string.transactions_search_placeholder)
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
                                title = stringResource(
                                    if (filtersActive) R.string.transactions_no_match_title
                                    else R.string.transactions_empty_title
                                ),
                                description = stringResource(
                                    if (filtersActive) R.string.transactions_no_match_desc
                                    else R.string.transactions_empty_desc
                                ),
                                actionLabel = if (filtersActive) stringResource(R.string.transactions_clear_filters) else null,
                                onAction = if (filtersActive) viewModel::clearFilters else null
                            )
                        }
                    }

                    else -> LazyColumn(
                        state = listState,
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
                            val retryTitle = stringResource(R.string.transactions_retry_title)
                            val retryMessage = stringResource(
                                R.string.transactions_retry_message,
                                formatMoney(tx.amount),
                                tx.rechargeNumber
                            )
                            val retryLabel = stringResource(R.string.common_retry)
                            TransactionRow(
                                transaction = tx,
                                onClick = { viewModel.selectTransaction(tx.id) },
                                onRetry = if (tx.attention().canRetry) {
                                    {
                                        confirmAction = ConfirmRecharge(
                                            title = retryTitle,
                                            message = retryMessage,
                                            confirmLabel = retryLabel,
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
                                CasriLoadingState(message = stringResource(R.string.transactions_loading_more))
                            }

                            is LoadState.Error -> item(key = "append_error") {
                                CasriErrorState(
                                    message = append.error.message
                                        ?: stringResource(R.string.transactions_append_error),
                                    onRetry = { transactions.retry() }
                                )
                            }

                            else -> item(key = "end_of_list") {
                                Text(
                                    text = stringResource(R.string.transactions_end_of_list),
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
        val retryTitle = stringResource(R.string.transactions_retry_title)
        val retryMessage = stringResource(
            R.string.transactions_retry_message,
            formatMoney(transaction.amount),
            transaction.rechargeNumber
        )
        val retryLabel = stringResource(R.string.common_retry)
        val approveTitle = stringResource(R.string.transactions_approve_title)
        val approveMessage = stringResource(
            R.string.transactions_approve_message,
            formatMoney(transaction.amount),
            transaction.rechargeNumber
        )
        val sendLabel = stringResource(R.string.transactions_send)
        TransactionDetailsSheet(
            transaction = transaction,
            bundleLabel = state.bundles.firstOrNull {
                it.plan == transaction.plan && it.amount == transaction.amount
            }?.label ?: BundleDefaults.all.firstOrNull {
                it.plan == transaction.plan && it.amount == transaction.amount
            }?.label,
            showRemoteRecharge = !state.amtelSimReady,
            onDismiss = viewModel::clearSelection,
            onRetry = {
                confirmAction = ConfirmRecharge(
                    title = retryTitle,
                    message = retryMessage,
                    confirmLabel = retryLabel,
                    onConfirm = {
                        viewModel.retry(transaction.id)
                        viewModel.clearSelection()
                    }
                )
            },
            onApprove = {
                confirmAction = ConfirmRecharge(
                    title = approveTitle,
                    message = approveMessage,
                    confirmLabel = sendLabel,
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
            onRemoteRecharge = { viewModel.startRemoteRecharge(transaction) },
            onDismissTransaction = {
                viewModel.dismiss(transaction.id)
            }
        )
    }

    manualSendFor?.let { tx ->
        val sendBundleTitle = stringResource(R.string.transactions_send_bundle_title)
        val sendBundleLabel = stringResource(R.string.transactions_send)
        BundlePickerSheet(
            transaction = tx,
            bundles = state.bundles,
            onDismiss = { manualSendFor = null },
            onSelect = { plan, amount ->
                confirmAction = ConfirmRecharge(
                    title = sendBundleTitle,
                    message = context.getString(
                        R.string.transactions_send_bundle_message,
                        formatMoney(amount),
                        plan.displayName(),
                        tx.rechargeNumber
                    ),
                    confirmLabel = sendBundleLabel,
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
                TextButton(onClick = { confirmAction = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    state.remoteRechargeFor?.let { transaction ->
        AlertDialog(
            onDismissRequest = viewModel::closeRemoteRecharge,
            title = { Text("Recharge on another phone") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)) {
                    Text(
                        "${transaction.customerName} · ${formatMoney(transaction.amount)} · ${transaction.rechargeNumber}",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        "The other phone must be online, registered, and have an Amtel SIM ready. It re-checks this transaction before sending, and you can still cancel from its 5-second overlay.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (state.remoteRechargeLoading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (state.remoteRechargeRequestId == null) {
                        state.remoteRechargeDevices.forEach { device ->
                            TextButton(
                                onClick = { viewModel.sendRemoteRecharge(device.id) },
                                enabled = !state.remoteRechargeLoading,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(device.displayName)
                                    Text(
                                        if (device.amtelSendReady) "Amtel SIM ready" else "Amtel SIM not ready",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            "Status: ${state.remoteRechargeStatus ?: "PENDING"}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        if (state.remoteRechargeStatus !in setOf("ACCEPTED", "REJECTED", "EXPIRED", "CANCELLED")) {
                            TextButton(
                                onClick = viewModel::cancelRemoteRecharge,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Cancel request") }
                        }
                    }
                    state.remoteRechargeMessage?.let { message ->
                        Text(
                            message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::closeRemoteRecharge) { Text("Close") }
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
    showRemoteRecharge: Boolean,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onApprove: () -> Unit,
    onSendBundle: () -> Unit,
    onRemoteRecharge: () -> Unit,
    onDismissTransaction: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var now by remember(transaction.id) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(transaction.id, transaction.status) {
        if (transaction.status == TransactionStatus.CONFIRMED) {
            while (true) {
                delay(15_000)
                now = System.currentTimeMillis()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DetailLine(
                        "Amtel recharge number",
                        transaction.rechargeNumber,
                        Modifier.weight(1f)
                    )
                    NumberActions(
                        value = transaction.rechargeNumber,
                        copyDescription = "Copy Amtel recharge number"
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DetailLine("Payment number", transaction.payingNumber, Modifier.weight(1f))
                    NumberActions(
                        value = transaction.payingNumber,
                        copyDescription = "Copy payment number"
                    )
                }
                DetailLine("Plan", transaction.plan.displayWithCode())
                if (transaction.status == TransactionStatus.CONFIRMED &&
                    (transaction.plan == PlanType.TANAAD_ZONE_1 ||
                        transaction.plan == PlanType.TANAAD_ZONE_2)
                ) {
                    DetailLine("Bundle expiry", "No expiry date")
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
                transaction.amtelConfirmationRef?.let { confirmationRef ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DetailLine("Confirmation reference", confirmationRef, Modifier.weight(1f))
                        CopyValueButton(
                            value = confirmationRef,
                            description = "Copy confirmation reference"
                        )
                    }
                }
                DetailLine("Recorded", formatDateTime(transaction.receivedAt))
            }

            when (transaction.status) {
                TransactionStatus.FAILED -> {
                    CasriPrimaryButton(text = "Retry recharge", onClick = onRetry, modifier = Modifier.fillMaxWidth())
                    if (showRemoteRecharge) {
                        CasriSecondaryButton(
                            text = "Recharge on another phone",
                            onClick = onRemoteRecharge,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    CasriTextAction(text = "Dismiss transaction", onClick = onDismissTransaction)
                }

                TransactionStatus.MANUAL_REVIEW -> {
                    CasriPrimaryButton(text = "Approve & Send", onClick = onApprove, modifier = Modifier.fillMaxWidth())
                    if (showRemoteRecharge) {
                        CasriSecondaryButton(
                            text = "Recharge on another phone",
                            onClick = onRemoteRecharge,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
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

            if (transaction.status == TransactionStatus.CONFIRMED &&
                transaction.plan != PlanType.TANAAD_ZONE_1 &&
                transaction.plan != PlanType.TANAAD_ZONE_2
            ) {
                val durationMs = bundleExpiryDurationMs(transaction.plan, bundleLabel)
                if (durationMs != null) {
                    Spacer(Modifier.height(CasriSpacing.Tight))
                    BundleTimeRemaining(
                        expiryTimestamp = transaction.timestamp + durationMs,
                        durationMs = durationMs,
                        now = now
                    )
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
private fun DetailLine(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueStyle: TextStyle = MaterialTheme.typography.bodyLarge
) {
    Column(modifier = modifier.padding(vertical = 2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text = value, style = valueStyle)
    }
}

@Composable
private fun BundleTimeRemaining(expiryTimestamp: Long, durationMs: Long, now: Long) {
    val remainingMs = (expiryTimestamp - now).coerceAtLeast(0L)
    // Fraction of the bundle still remaining: the bar shrinks as time runs out.
    val fraction = if (durationMs > 0L) {
        (remainingMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(
            text = "Time remaining",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = formatRemainingBundleTime(expiryTimestamp, now),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50)),
            color = CasriTheme.colors.success,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}
