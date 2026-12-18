package com.amtel.autorecharge.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.amtel.autorecharge.R
import com.amtel.autorecharge.domain.automation.BackgroundOperationPolicy
import com.amtel.autorecharge.domain.automation.BatteryOptimizationState
import com.amtel.autorecharge.domain.automation.BatterySettingsOutcome
import com.amtel.autorecharge.presentation.theme.CasriSpacing

/**
 * Concise, honest guidance about running automatic recharge while the phone is locked.
 * Shared by first-run onboarding and Settings so both explain the same limits.
 *
 * The app never disables battery optimization itself; the action opens Android's own screen.
 */
@Composable
fun BackgroundOperationGuidance(
    batteryExempt: Boolean?,
    onOpenBatterySettings: () -> Boolean,
    modifier: Modifier = Modifier
) {
    var showFallback by remember { mutableStateOf(false) }
    val batteryState = BackgroundOperationPolicy.batteryState(batteryExempt)
    val statusText = when (batteryState) {
        BatteryOptimizationState.UNRESTRICTED -> stringResource(R.string.background_operation_status_unrestricted)
        BatteryOptimizationState.RESTRICTED -> stringResource(R.string.background_operation_status_restricted)
        BatteryOptimizationState.UNKNOWN -> stringResource(R.string.background_operation_status_unknown)
    }
    val readiness = when (batteryState) {
        BatteryOptimizationState.UNRESTRICTED -> CasriReadiness.ALLOWED
        BatteryOptimizationState.RESTRICTED -> CasriReadiness.NEEDS_ATTENTION
        BatteryOptimizationState.UNKNOWN -> CasriReadiness.NOT_ALLOWED
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
    ) {
        Text(
            text = stringResource(R.string.background_operation_title),
            style = MaterialTheme.typography.titleSmall
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.background_operation_battery_label),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            CasriStatusPill(text = statusText, readiness = readiness)
        }
        GuidanceText(stringResource(R.string.background_operation_battery_explain))
        GuidanceText(stringResource(R.string.background_operation_ussd_explain))
        GuidanceText(stringResource(R.string.background_operation_confirmation))
        CasriSecondaryButton(
            text = stringResource(R.string.background_operation_open_settings),
            onClick = {
                val outcome = BackgroundOperationPolicy.outcome(onOpenBatterySettings())
                showFallback = outcome == BatterySettingsOutcome.SHOW_MANUAL_INSTRUCTIONS
            },
            modifier = Modifier.fillMaxWidth()
        )
        if (showFallback) {
            Text(
                text = stringResource(R.string.background_operation_fallback),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun GuidanceText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
