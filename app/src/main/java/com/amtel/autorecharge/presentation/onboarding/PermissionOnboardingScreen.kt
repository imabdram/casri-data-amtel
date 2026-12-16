package com.amtel.autorecharge.presentation.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.R
import com.amtel.autorecharge.presentation.components.CasriCard
import com.amtel.autorecharge.presentation.components.CasriPrimaryButton
import com.amtel.autorecharge.presentation.components.CasriReadiness
import com.amtel.autorecharge.presentation.components.CasriSecondaryButton
import com.amtel.autorecharge.presentation.components.CasriStatusPill
import com.amtel.autorecharge.presentation.theme.CasriSpacing

/** Android-free snapshot of the setup items shown during first-run onboarding. */
data class OnboardingStatus(
    val smsGranted: Boolean = false,
    val phoneGranted: Boolean = false,
    val notificationsRequired: Boolean = false,
    val notificationsGranted: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false
) {
    val allSatisfied: Boolean
        get() = smsGranted &&
            phoneGranted &&
            (!notificationsRequired || notificationsGranted) &&
            batteryOptimizationIgnored
}

/**
 * First-run setup explanation. Every action is user-triggered: this screen never launches a
 * permission request or a settings screen on its own, and callbacks do not chain into each other.
 */
@Composable
fun PermissionOnboardingScreen(
    status: OnboardingStatus,
    onRequestSms: () -> Unit,
    onRequestPhone: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onContinueLater: () -> Unit,
    onFinish: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CasriSpacing.Section)
                .padding(vertical = CasriSpacing.Large),
            verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)
        ) {
            Text(stringResource(R.string.onboarding_title), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.onboarding_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (status.allSatisfied) {
                CasriCard {
                    Text(stringResource(R.string.onboarding_all_set_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.onboarding_all_set_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SetupItem(
                title = stringResource(R.string.onboarding_sms_title),
                description = stringResource(R.string.onboarding_sms_desc),
                granted = status.smsGranted,
                actionLabel = stringResource(R.string.onboarding_sms_action),
                onAction = onRequestSms
            )
            SetupItem(
                title = stringResource(R.string.onboarding_phone_title),
                description = stringResource(R.string.onboarding_phone_desc),
                granted = status.phoneGranted,
                actionLabel = stringResource(R.string.onboarding_phone_action),
                onAction = onRequestPhone
            )
            if (status.notificationsRequired) {
                SetupItem(
                    title = stringResource(R.string.onboarding_notifications_title),
                    description = stringResource(R.string.onboarding_notifications_desc),
                    granted = status.notificationsGranted,
                    actionLabel = stringResource(R.string.onboarding_notifications_action),
                    onAction = onRequestNotifications
                )
            }
            SetupItem(
                title = stringResource(R.string.onboarding_battery_title),
                description = stringResource(R.string.onboarding_battery_desc),
                granted = status.batteryOptimizationIgnored,
                actionLabel = stringResource(R.string.onboarding_battery_action),
                onAction = onOpenBatterySettings
            )

            Spacer(Modifier.height(CasriSpacing.Compact))
            if (status.allSatisfied) {
                CasriPrimaryButton(
                    text = stringResource(R.string.onboarding_continue_app),
                    onClick = onFinish,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            CasriSecondaryButton(
                text = stringResource(R.string.onboarding_continue_later),
                onClick = onContinueLater,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                stringResource(R.string.onboarding_finish_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SetupItem(
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    CasriCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(CasriSpacing.Tight))
            CasriStatusPill(
                text = stringResource(if (granted) R.string.onboarding_granted else R.string.onboarding_needed),
                readiness = if (granted) CasriReadiness.ALLOWED else CasriReadiness.NEEDS_ATTENTION
            )
        }
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!granted) {
            Spacer(Modifier.height(CasriSpacing.Tight))
            CasriSecondaryButton(
                text = actionLabel,
                onClick = onAction,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
