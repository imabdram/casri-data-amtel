package com.amtel.autorecharge.presentation.dashboard

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amtel.autorecharge.presentation.components.BalanceHero
import com.amtel.autorecharge.presentation.components.CasriScaffold
import com.amtel.autorecharge.presentation.components.MetricCard
import com.amtel.autorecharge.presentation.components.SectionHeader
import com.amtel.autorecharge.presentation.theme.CasriSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onOpenUnknownPayments: () -> Unit,
    onOpenCustomers: () -> Unit,
    onOpenTransactions: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    CasriScaffold(
        topBar = {
            TopAppBar(
                title = { Text("casri data amtel") },
                actions = {
                    Switch(
                        checked = state.masterSwitchOn,
                        onCheckedChange = viewModel::setMasterSwitch,
                        modifier = Modifier.padding(end = CasriSpacing.Screen)
                    )
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = CasriSpacing.Screen)
                .padding(top = CasriSpacing.Screen, bottom = CasriSpacing.Large)
                .verticalScroll(rememberScrollState())
        ) {
            BalanceHero(
                amount = state.evcBalance?.let { "\$%.2f".format(it) } ?: "—",
                supportingText = if (state.masterSwitchOn) "Automation is active" else "Automation is paused"
            )

            SectionHeader(
                title = "Today at a glance",
                subtitle = "Confirmed recharge activity",
                modifier = Modifier.padding(top = CasriSpacing.Hero)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = CasriSpacing.Compact),
                horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
            ) {
                MetricCard(
                    title = "Today",
                    value = "${state.todayRecharges}",
                    supportingText = "\$%.2f".format(state.todayTotal),
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    title = "Pending",
                    value = "${state.pendingCount}",
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    title = "Failed",
                    value = "${state.failedCount}",
                    modifier = Modifier.weight(1f)
                )
            }

            SectionHeader(
                title = "Quick actions",
                subtitle = "Review and manage your recharge workflow",
                modifier = Modifier.padding(top = CasriSpacing.Hero)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = CasriSpacing.Compact),
                horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
            ) {
                AssistChip(
                    onClick = onOpenUnknownPayments,
                    label = { Text("Unknown (${state.unknownPaymentsCount})") },
                    leadingIcon = { Icon(Icons.Default.Warning, contentDescription = null) }
                )
                AssistChip(
                    onClick = onOpenCustomers,
                    label = { Text("Customers") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) }
                )
                AssistChip(
                    onClick = onOpenTransactions,
                    label = { Text("Transactions") }
                )
            }
        }
    }
}
