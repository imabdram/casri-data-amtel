package com.amtel.autorecharge.presentation.dashboard

import androidx.compose.foundation.background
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.amtel.autorecharge.presentation.theme.CasriSpacing
import com.amtel.autorecharge.presentation.theme.CasriTheme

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
                title = "Casri Data Amtel",
                subtitle = "Automatic Recharge Controller"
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
                    secondaryText = "Sales today ${formatMoney(state.todaySales)}"
                )

                if (state.unknownPaymentsCount > 0) {
                    CasriBanner(
                        tone = CasriBannerTone.WARNING,
                        title = "${state.unknownPaymentsCount} Unknown payments, add a customers",
                        message = "payments did not matched to a customer.",
                        modifier = Modifier.padding(top = CasriSpacing.Micro)
                    )
                }
                if (state.actionNeededCount > 0) {
                    CasriBanner(
                        tone = CasriBannerTone.ERROR,
                        title = "${state.actionNeededCount} transaction(s) need attention",
                        message = "Retry, approve or dismiss them from Transactions."
                    )
                }

                SectionHeader(
                    title = "Today at a glance",
                    subtitle = "Confirmed recharge activity · ${formatMoney(state.todayTotal)} today",
                    modifier = Modifier.padding(top = CasriSpacing.Tight)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)) {
                    MetricCard(
                        title = "Today",
                        value = state.todayRecharges.toString(),
                        icon = Icons.Default.CheckCircle,
                        tone = MetricTone.SUCCESS,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        title = "Pending",
                        value = state.pendingCount.toString(),
                        icon = Icons.Default.Schedule,
                        tone = MetricTone.WARNING,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        title = "Failed",
                        value = state.failedCount.toString(),
                        icon = Icons.Default.Warning,
                        tone = MetricTone.ERROR,
                        modifier = Modifier.weight(1f)
                    )
                }

                QuickActionCard(
                    title = "Unknown payments",
                    subtitle = if (state.unknownPaymentsCount > 0) {
                        "${state.unknownPaymentsCount} waiting for a customer"
                    } else {
                        "Payments not matched to a customer"
                    },
                    icon = Icons.Default.Warning,
                    badge = state.unknownPaymentsCount.takeIf { it > 0 },
                    onClick = onOpenUnknownPayments
                )

                SectionHeader(
                    title = "Recent activity",
                    subtitle = "Latest confirmed recharge",
                    actionLabel = "View all",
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
private fun OnlineStatusCard(
    state: DashboardViewModel.DashboardState,
    onOpenAccount: () -> Unit
) {
    val statusColor = if (state.internetAvailable) CasriTheme.colors.success
    else MaterialTheme.colorScheme.onSurfaceVariant
    CasriCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(9.dp).background(statusColor, CircleShape)
            )
            Spacer(Modifier.width(CasriSpacing.Tight))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (state.internetAvailable) "Online" else "Offline",
                    style = MaterialTheme.typography.titleSmall,
                    color = statusColor
                )
                Text(
                    text = when {
                        !state.internetAvailable -> "Local payments and recharges remain available."
                        !state.accountSignedIn -> "Sign in to connect this phone to your account."
                        else -> "This phone is connected to your operator account."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            CasriTextAction(text = if (state.accountSignedIn) "Account" else "Sign in", onClick = onOpenAccount)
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
            "Turn on automatic recharge to process matching payments."
        AutomationReadinessStatus.ACTION_NEEDED ->
            "Missing: ${readiness.missing.joinToString { it.label }}. Finish setup to enable automatic recharge."
        AutomationReadinessStatus.READY ->
            "Incoming payments from trusted senders are recharged automatically."
    }

    CasriCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Automatic recharge", style = MaterialTheme.typography.titleMedium)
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
                CasriTextAction(text = "Check settings", onClick = onOpenSettings)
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
                "No confirmed recharges yet",
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                "Confirmed recharges will appear here as soon as Amtel sends a confirmation SMS.",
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
