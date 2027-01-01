package com.amtel.autorecharge.presentation.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amtel.autorecharge.R
import com.amtel.autorecharge.domain.automation.AutomationReadinessStatus
import com.amtel.autorecharge.presentation.components.BalanceHero
import com.amtel.autorecharge.presentation.components.CasriBanner
import com.amtel.autorecharge.presentation.components.CasriBannerTone
import com.amtel.autorecharge.presentation.components.CasriCard
import com.amtel.autorecharge.presentation.components.CasriScreenHeader
import com.amtel.autorecharge.presentation.components.CasriTextAction
import com.amtel.autorecharge.presentation.components.SectionHeader
import com.amtel.autorecharge.presentation.components.SyncPullToRefresh
import com.amtel.autorecharge.presentation.format.formatDateTime
import com.amtel.autorecharge.presentation.format.formatMoneyExact
import com.amtel.autorecharge.presentation.format.formatWalletAmount
import com.amtel.autorecharge.presentation.theme.CasriSpacing
import com.amtel.autorecharge.presentation.theme.CasriTheme

/** Below this Amtel EVC balance the Dashboard offers a top-up. */
private const val LOW_BALANCE_THRESHOLD = 2.0

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onOpenCustomers: () -> Unit,
    onOpenTransactions: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccount: () -> Unit,
    reselectSignal: Long = 0L
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    val scrollState = rememberScrollState()

    // Tapping the Dashboard tab again returns the page to its top.
    var handledReselect by rememberSaveable { mutableLongStateOf(0L) }
    LaunchedEffect(reselectSignal) {
        if (reselectSignal > handledReselect) {
            handledReselect = reselectSignal
            scrollState.animateScrollTo(0)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.refreshReadiness()
                viewModel.refreshSinceLastVisit()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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
                    title = stringResource(R.string.dashboard_title),
                    subtitle = stringResource(R.string.dashboard_subtitle)
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = CasriSpacing.Section)
                        .padding(bottom = CasriSpacing.Hero),
                    verticalArrangement = Arrangement.spacedBy(CasriSpacing.Large)
                ) {
                    PhoneStatusCard(
                        state = state,
                        onToggle = viewModel::setMasterSwitch,
                        onOpenSettings = onOpenSettings,
                        onOpenAccount = onOpenAccount
                    )

                    state.sinceLastVisit?.let { summary ->
                        SinceLastVisitStrip(
                            summary = summary,
                            onOpenTransactions = onOpenTransactions,
                            onDismiss = viewModel::dismissSinceLastVisit
                        )
                    }

                    val walletNow = remember { System.currentTimeMillis() }
                    BalanceHero(
                        amount = state.evcBalance?.let { formatMoneyExact(it) } ?: "—",
                        label = stringResource(R.string.dashboard_evc_balance),
                        footer = {
                            Column {
                                if (state.evcBalance?.let { it < LOW_BALANCE_THRESHOLD } == true) {
                                    TopUpAction(
                                        inProgress = state.topUpInProgress,
                                        message = state.topUpMessage,
                                        onClick = viewModel::topUpAmtel
                                    )
                                    Spacer(Modifier.height(CasriSpacing.Compact))
                                }
                                WalletBalanceRows(
                                    rows = WalletBalanceSummary.rows(state.walletBalances, walletNow),
                                    loading = !state.walletBalancesLoaded &&
                                        state.walletBalancesError == null,
                                    error = state.walletBalancesError,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    )

                    if (state.actionNeededCount > 0) {
                        CasriBanner(
                            tone = CasriBannerTone.ERROR,
                            title = pluralStringResource(
                                R.plurals.dashboard_action_needed_title,
                                state.actionNeededCount,
                                state.actionNeededCount
                            ),
                            message = stringResource(R.string.dashboard_retry_message),
                            modifier = Modifier.clickable(onClick = onOpenTransactions)
                        )
                    }

                    TodaySection(state = state)

                    RecentActivitySection(
                        state = state,
                        onOpenTransactions = onOpenTransactions
                    )
                }
            }
        }
    }
}

@Composable
private fun SinceLastVisitStrip(
    summary: DashboardViewModel.SinceLastVisit,
    onOpenTransactions: () -> Unit,
    onDismiss: () -> Unit
) {
    val parts = buildList {
        if (summary.recharges > 0) {
            add(if (summary.recharges == 1) "1 new recharge" else "${summary.recharges} new recharges")
        }
        if (summary.unknownPayments > 0) {
            add(
                if (summary.unknownPayments == 1) "1 new unknown payment"
                else "${summary.unknownPayments} new unknown payments"
            )
        }
    }
    if (parts.isEmpty()) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onOpenTransactions)
            .padding(horizontal = CasriSpacing.Screen, vertical = CasriSpacing.Compact),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape)
        )
        Spacer(Modifier.width(CasriSpacing.Tight))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "New since your last visit",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = relativeTime(summary.at),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = parts.joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = "View",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        IconButton(onClick = onDismiss) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Dismiss",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun relativeTime(timestamp: Long): String {
    val diff = System.currentTimeMillis() - timestamp
    return when {
        diff < 60_000 -> "just now"
        diff < 3_600_000 -> "${diff / 60_000} min ago"
        diff < 86_400_000 -> "${diff / 3_600_000} h ago"
        else -> "${diff / 86_400_000} d ago"
    }
}

@Composable
private fun PhoneStatusCard(
    state: DashboardViewModel.DashboardState,
    onToggle: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccount: () -> Unit
) {
    val readiness = state.readiness
    val ready = readiness.isReady
    val online = state.internetAvailable && state.accountSignedIn
    val automationColor = when (readiness.status) {
        AutomationReadinessStatus.PAUSED -> MaterialTheme.colorScheme.onSurfaceVariant
        AutomationReadinessStatus.READY -> CasriTheme.colors.success
        AutomationReadinessStatus.ACTION_NEEDED -> MaterialTheme.colorScheme.error
    }
    val automationDescription = when (readiness.status) {
        AutomationReadinessStatus.PAUSED ->
            stringResource(R.string.dashboard_automation_paused)
        AutomationReadinessStatus.ACTION_NEEDED ->
            stringResource(
                R.string.dashboard_automation_missing,
                readiness.missing.joinToString { it.label }
            )
        AutomationReadinessStatus.READY ->
            stringResource(R.string.dashboard_automation_ready)
    }
    CasriCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.dashboard_automation_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = automationDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(CasriSpacing.Compact))
            Switch(checked = state.masterSwitchOn, onCheckedChange = onToggle)
        }
        Row(
            modifier = Modifier.padding(top = CasriSpacing.Tight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusDot(automationColor)
            Spacer(Modifier.width(CasriSpacing.Tight))
            Text(
                text = readiness.status.label,
                style = MaterialTheme.typography.labelMedium,
                color = automationColor
            )
            Spacer(Modifier.width(CasriSpacing.Large))
            StatusDot(
                if (online) CasriTheme.colors.success else MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.width(CasriSpacing.Tight))
            Text(
                text = stringResource(
                    if (online) R.string.common_online else R.string.common_offline
                ),
                style = MaterialTheme.typography.labelMedium,
                color = if (online) CasriTheme.colors.success else MaterialTheme.colorScheme.error
            )
            if (!ready) {
                Spacer(Modifier.weight(1f))
                CasriTextAction(
                    text = stringResource(R.string.dashboard_check_settings),
                    onClick = onOpenSettings
                )
            }
        }
    }
}

@Composable
private fun StatusDot(color: Color) {
    Box(
        modifier = Modifier
            .size(8.dp)
            .background(color, CircleShape)
    )
}

@Composable
private fun TodaySection(state: DashboardViewModel.DashboardState) {
    Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)) {
        SectionHeader(
            title = stringResource(R.string.dashboard_today_title),
            subtitle = stringResource(R.string.dashboard_today_subtitle)
        )
        CasriCard {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${state.todayRecharges} confirmed",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatMoneyExact(state.todaySales),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${formatMoneyExact(state.todayTotal)} recharged",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(CasriSpacing.Micro)
                ) {
                    QuietStat(
                        label = stringResource(R.string.dashboard_pending),
                        value = state.pendingCount.toString()
                    )
                    QuietStat(
                        label = stringResource(R.string.dashboard_failed),
                        value = state.failedCount.toString(),
                        valueColor = if (state.failedCount > 0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
            if (state.queueLength > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(top = CasriSpacing.Compact),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
                )
                Text(
                    text = pluralStringResource(
                        R.plurals.dashboard_queue_waiting,
                        state.queueLength,
                        state.queueLength
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = CasriSpacing.Tight)
                )
            }
        }
    }
}

@Composable
private fun QuietStat(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = valueColor
        )
    }
}

@Composable
private fun TopUpAction(
    inProgress: Boolean,
    message: String?,
    onClick: () -> Unit
) {
    val contentColor = MaterialTheme.colorScheme.onPrimary
    val shape = RoundedCornerShape(8.dp)
    Column {
        Row(
            modifier = Modifier
                .clip(shape)
                .border(1.dp, contentColor.copy(alpha = 0.35f), shape)
                .clickable(enabled = !inProgress, onClick = onClick)
                .padding(horizontal = CasriSpacing.Tight, vertical = CasriSpacing.Micro),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
        ) {
            if (inProgress) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.5.dp,
                    color = contentColor
                )
            }
            Text(
                text = "Top up · $AMTEL_TOP_UP_USSD",
                style = MaterialTheme.typography.labelSmall,
                color = contentColor
            )
        }
        message?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.80f),
                modifier = Modifier.padding(top = CasriSpacing.Micro)
            )
        }
    }
}

@Composable
internal fun WalletBalanceRows(
    rows: List<WalletBalanceRow>,
    loading: Boolean,
    error: String?,
    contentColor: Color
) {
    Column {
        if (loading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = contentColor
                )
                Text(
                    stringResource(R.string.dashboard_wallet_loading),
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.80f)
                )
            }
        }
        error?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.90f),
                modifier = Modifier.padding(top = CasriSpacing.Tight)
            )
        }
        if (rows.isNotEmpty()) {
            if (loading || error != null) Spacer(Modifier.height(CasriSpacing.Tight))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                rows.forEachIndexed { index, row ->
                    if (index > 0) {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = CasriSpacing.Tight)
                                .width(1.dp)
                                .height(28.dp)
                                .background(contentColor.copy(alpha = 0.25f))
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = row.wallet.displayName,
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = row.balance?.let {
                                formatWalletAmount(it.currency, it.balance)
                            } ?: stringResource(R.string.dashboard_wallet_not_received),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold
                            ),
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentActivitySection(
    state: DashboardViewModel.DashboardState,
    onOpenTransactions: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)) {
        SectionHeader(
            title = stringResource(R.string.dashboard_recent_activity),
            subtitle = stringResource(R.string.dashboard_recent_subtitle),
            actionLabel = stringResource(R.string.dashboard_view_all),
            onAction = onOpenTransactions
        )
        RecentActivityCard(state = state, onOpenTransactions = onOpenTransactions)
    }
}

@Composable
private fun RecentActivityCard(
    state: DashboardViewModel.DashboardState,
    onOpenTransactions: () -> Unit
) {
    val last = state.lastSuccessfulRecharge
    if (last == null) {
        CasriCard {
            Text(
                stringResource(R.string.dashboard_no_confirmed),
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                stringResource(R.string.dashboard_no_confirmed_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    CasriCard(onClick = onOpenTransactions) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(last.customerName, style = MaterialTheme.typography.titleSmall)
                Text(
                    formatDateTime(last.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                formatMoneyExact(last.amount),
                style = MaterialTheme.typography.titleMedium
            )
        }
        HorizontalDivider(
            modifier = Modifier.padding(top = CasriSpacing.Compact),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
        )
        Row(
            modifier = Modifier.padding(top = CasriSpacing.Tight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusDot(CasriTheme.colors.success)
            Spacer(Modifier.width(CasriSpacing.Tight))
            Text(
                text = stringResource(R.string.dashboard_confirmed_stamp),
                style = MaterialTheme.typography.labelSmall,
                color = CasriTheme.colors.success
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(R.string.dashboard_amtel_sms),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
