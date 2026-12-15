package com.amtel.autorecharge.presentation.automation

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amtel.autorecharge.presentation.components.CasriCard
import com.amtel.autorecharge.presentation.components.CasriReadiness
import com.amtel.autorecharge.presentation.components.CasriScreenHeader
import com.amtel.autorecharge.presentation.components.CasriStatusPill
import com.amtel.autorecharge.presentation.format.formatDateTime
import com.amtel.autorecharge.presentation.format.formatMoney
import com.amtel.autorecharge.presentation.theme.CasriSpacing

@Composable
fun AutomationScreen(viewModel: AutomationViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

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
                title = "Automation",
                subtitle = "Background recharge status"
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = CasriSpacing.Section)
                    .padding(bottom = CasriSpacing.Large),
                verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)
            ) {
                StatusCard(
                    title = "SMS listener",
                    value = if (state.smsListenerActive) "Active" else "Inactive",
                    ready = state.smsListenerActive
                )
                StatusCard(
                    title = "USSD executor",
                    value = when {
                        state.amtelSimNotOnDevice -> "Blocked: Amtel SIM is not on this device"
                        state.subscriptionId < 0 -> "Blocked: no Amtel SIM selected"
                        else -> state.ussdStatus
                    },
                    ready = state.subscriptionId >= 0 && !state.amtelSimNotOnDevice
                )
                StatusCard(
                    title = "Selected SIM",
                    value = when {
                        state.amtelSimNotOnDevice -> "Not on this device"
                        state.subscriptionId >= 0 -> "SIM ${state.subscriptionId}"
                        else -> "No SIM selected"
                    },
                    ready = state.subscriptionId >= 0 && !state.amtelSimNotOnDevice
                )
                StatusCard(
                    title = "Queue length",
                    value = "${state.queueLength}",
                    ready = state.queueLength == 0
                )

                state.lastSuccessfulRecharge?.let { tx ->
                    CasriCard {
                        Text("Last successful recharge", style = MaterialTheme.typography.labelMedium)
                        Text(
                            "${tx.customerName} · ${formatMoney(tx.amount)}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            formatDateTime(tx.timestamp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusCard(title: String, value: String, ready: Boolean) {
    CasriCard(contentPadding = PaddingValues(CasriSpacing.Compact)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(CasriSpacing.Tight))
            CasriStatusPill(
                text = value,
                readiness = if (ready) CasriReadiness.ALLOWED else CasriReadiness.NEEDS_ATTENTION
            )
        }
    }
}
