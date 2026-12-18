package com.amtel.autorecharge.presentation.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amtel.autorecharge.R
import com.amtel.autorecharge.domain.automation.AutomationReadinessStatus
import com.amtel.autorecharge.presentation.components.BalanceHero
import com.amtel.autorecharge.presentation.components.CasriBanner
import com.amtel.autorecharge.presentation.components.CasriBannerTone
import com.amtel.autorecharge.presentation.components.CasriCard
import com.amtel.autorecharge.presentation.components.CasriScreenHeader
import com.amtel.autorecharge.presentation.components.CasriTextAction
import com.amtel.autorecharge.presentation.components.MetricCard
import com.amtel.autorecharge.presentation.components.MetricTone
import com.amtel.autorecharge.presentation.components.SectionHeader
import com.amtel.autorecharge.presentation.components.SyncPullToRefresh
import com.amtel.autorecharge.presentation.format.formatDateTime
import com.amtel.autorecharge.presentation.format.formatMoney
import com.amtel.autorecharge.presentation.format.formatTimeAgo
import com.amtel.autorecharge.presentation.format.formatWalletAmount
import com.amtel.autorecharge.presentation.theme.CasriSpacing
import com.amtel.autorecharge.presentation.theme.CasriTheme
import kotlinx.coroutines.delay

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onOpenUnknownPayments: () -> Unit,
    onOpenCustomers: () -> Unit,
    onOpenTransactions: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccount: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.refreshReadiness()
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
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = CasriSpacing.Section)
                    .padding(bottom = CasriSpacing.Hero),
                verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)
            ) {
                AutomationCard(
                    state = state,
                    onToggle = viewModel::setMasterSwitch,
                    onOpenSettings = onOpenSettings
                )

                OnlineStatusCard(state = state, onOpenAccount = onOpenAccount)

                BalanceHero(
                    amount = state.evcBalance?.let { formatMoney(it) } ?: "—",
                    label = stringResource(R.string.dashboard_evc_balance),
                    secondaryText = stringResource(R.string.dashboard_sales_today, formatMoney(state.todaySales))
                )

                WalletBalancesSection(state = state)

                if (state.actionNeededCount > 0) {
                    CasriBanner(
                        tone = CasriBannerTone.ERROR,
                        title = stringResource(R.string.dashboard_action_needed_title, state.actionNeededCount),
                        message = stringResource(R.string.dashboard_retry_message),
                        modifier = Modifier.clickable(onClick = onOpenTransactions)
                    )
                }

                SectionHeader(
                    title = stringResource(R.string.dashboard_today_title),
                    subtitle = stringResource(R.string.dashboard_today_subtitle, formatMoney(state.todayTotal)),
                    modifier = Modifier.padding(top = CasriSpacing.Tight)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)) {
                    MetricCard(
                        title = stringResource(R.string.dashboard_today),
                        value = state.todayRecharges.toString(),
                        icon = Icons.Default.CheckCircle,
                        tone = MetricTone.SUCCESS,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        title = stringResource(R.string.dashboard_pending),
                        value = state.pendingCount.toString(),
                        icon = Icons.Default.Schedule,
                        tone = MetricTone.WARNING,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        title = stringResource(R.string.dashboard_failed),
                        value = state.failedCount.toString(),
                        icon = Icons.Default.Warning,
                        tone = MetricTone.ERROR,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (state.queueLength > 0) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.dashboard_queue_waiting,
                            state.queueLength,
                            state.queueLength
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                QuickActionCard(
                    title = stringResource(R.string.dashboard_unknown_payments),
                    subtitle = if (state.unknownPaymentsCount > 0) {
                        stringResource(R.string.dashboard_unknown_waiting, state.unknownPaymentsCount)
                    } else {
                        stringResource(R.string.dashboard_unknown_subtitle)
                    },
                    icon = Icons.Default.Warning,
                    badge = state.unknownPaymentsCount.takeIf { it > 0 },
                    onClick = onOpenUnknownPayments
                )

                SectionHeader(
                    title = stringResource(R.string.dashboard_recent_activity),
                    subtitle = stringResource(R.string.dashboard_recent_subtitle),
                    actionLabel = stringResource(R.string.dashboard_view_all),
                    onAction = onOpenTransactions,
                    modifier = Modifier.padding(top = CasriSpacing.Tight)
                )
                RecentActivityCard(state = state, onOpenTransactions = onOpenTransactions)
            }
        }
        }
    }
}

@Composable
private fun WalletBalancesSection(state: DashboardViewModel.DashboardState) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = System.currentTimeMillis()
        }
    }
    SectionHeader(
        title = stringResource(R.string.dashboard_wallet_balances),
        subtitle = stringResource(R.string.dashboard_wallet_subtitle),
        modifier = Modifier.padding(top = CasriSpacing.Tight)
    )
    WalletBalancesCard(
        rows = WalletBalanceSummary.rows(state.walletBalances, now),
        loading = !state.walletBalancesLoaded && state.walletBalancesError == null,
        error = state.walletBalancesError,
        now = now
    )
}

@Composable
internal fun WalletBalancesCard(
    rows: List<WalletBalanceRow>,
    loading: Boolean,
    error: String?,
    now: Long
) {
    CasriCard {
        Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)) {
            if (loading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        stringResource(R.string.dashboard_wallet_loading),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            error?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            rows.forEach { row ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(row.wallet.displayName, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = row.balance?.let {
                                stringResource(
                                    R.string.dashboard_wallet_from_sms,
                                    formatTimeAgo(it.updatedAt, now)
                                )
                            } ?: stringResource(R.string.dashboard_wallet_not_received),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = row.balance?.let {
                                formatWalletAmount(it.currency, it.balance)
                            } ?: stringResource(R.string.dashboard_wallet_unavailable),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (row.balance == null) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                        if (row.stale) {
                            Text(
                                stringResource(R.string.dashboard_wallet_stale),
                                style = MaterialTheme.typography.labelSmall,
                                color = CasriTheme.colors.warning
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlineStatusCard(
    state: DashboardViewModel.DashboardState,
    onOpenAccount: () -> Unit
) {
    // "Online" requires both a working internet connection and a signed-in account;
    // internet alone is not enough to call this phone online.
    val online = state.internetAvailable && state.accountSignedIn
    val statusColor = if (online) CasriTheme.colors.success else MaterialTheme.colorScheme.error
    CasriCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(9.dp).background(statusColor, CircleShape)
            )
            Spacer(Modifier.width(CasriSpacing.Tight))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(if (online) R.string.common_online else R.string.common_offline),
                    style = MaterialTheme.typography.titleSmall,
                    color = statusColor
                )
                Text(
                    text = when {
                        !state.internetAvailable -> stringResource(R.string.dashboard_local_available)
                        !state.accountSignedIn -> stringResource(R.string.dashboard_sign_in_connect)
                        else -> stringResource(R.string.dashboard_connected)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            CasriTextAction(
                text = stringResource(if (state.accountSignedIn) R.string.dashboard_account else R.string.common_sign_in),
                onClick = onOpenAccount
            )
        }
    }
}

@Composable
private fun AutomationCard(
    state: DashboardViewModel.DashboardState,
    onToggle: (Boolean) -> Unit,
    onOpenSettings: () -> Unit
) {
    val readiness = state.readiness
    val ready = readiness.isReady
    val statusText = readiness.status.label
    val statusColor = when (readiness.status) {
        AutomationReadinessStatus.PAUSED -> MaterialTheme.colorScheme.onSurfaceVariant
        AutomationReadinessStatus.READY -> CasriTheme.colors.success
        AutomationReadinessStatus.ACTION_NEEDED -> CasriTheme.colors.warning
    }
    val description = when (readiness.status) {
        AutomationReadinessStatus.PAUSED ->
            stringResource(R.string.dashboard_automation_paused)
        AutomationReadinessStatus.ACTION_NEEDED ->
            stringResource(R.string.dashboard_automation_missing, readiness.missing.joinToString { it.label })
        AutomationReadinessStatus.READY ->
            stringResource(R.string.dashboard_automation_ready)
    }

    CasriCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.dashboard_automation_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = description,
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
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(statusColor, CircleShape)
            )
            Spacer(Modifier.width(CasriSpacing.Tight))
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                color = statusColor
            )
            if (!ready) {
                Spacer(Modifier.weight(1f))
                CasriTextAction(text = stringResource(R.string.dashboard_check_settings), onClick = onOpenSettings)
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: Int? = null
) {
    CasriCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(CasriSpacing.Compact)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Spacer(Modifier.width(CasriSpacing.Tight))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
            if (badge != null) {
                SurfaceBadge(count = badge)
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SurfaceBadge(count: Int) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .background(MaterialTheme.colorScheme.errorContainer, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onErrorContainer
        )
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
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(CasriTheme.colors.successContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = CasriTheme.colors.success
                )
            }
            Spacer(Modifier.width(CasriSpacing.Compact))
            Column(modifier = Modifier.weight(1f)) {
                Text(last.customerName, style = MaterialTheme.typography.titleSmall)
                Text(
                    formatDateTime(last.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                formatMoney(last.amount),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
