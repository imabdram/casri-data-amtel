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
import androidx.compose.ui.unit.dp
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
            Text("Set up casri data amtel", style = MaterialTheme.typography.headlineSmall)
            Text(
                "A few Android permissions let the app match payment messages and send recharges " +
                    "on your Amtel SIM. Allow what you need now; you can change everything later in Settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (status.allSatisfied) {
                CasriCard {
                    Text("All set", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Every setup item is allowed. You can continue to the app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SetupItem(
                title = "SMS access",
                description = "Reads incoming payment messages so matching payments can be recharged.",
                granted = status.smsGranted,
                actionLabel = "Allow SMS access",
                onAction = onRequestSms
            )
            SetupItem(
                title = "Phone access",
                description = "Places the USSD recharge call on your Amtel SIM.",
                granted = status.phoneGranted,
                actionLabel = "Allow phone access",
                onAction = onRequestPhone
            )
            if (status.notificationsRequired) {
                SetupItem(
                    title = "Notifications",
                    description = "Shows recharge results and alerts.",
                    granted = status.notificationsGranted,
                    actionLabel = "Allow notifications",
                    onAction = onRequestNotifications
                )
            }
            SetupItem(
                title = "Battery optimization",
                description = "Keeps automatic recharge running when the screen is off.",
                granted = status.batteryOptimizationIgnored,
                actionLabel = "Open battery settings",
                onAction = onOpenBatterySettings
            )

            Spacer(Modifier.height(CasriSpacing.Compact))
            if (status.allSatisfied) {
                CasriPrimaryButton(
                    text = "Continue to app",
                    onClick = onFinish,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            CasriSecondaryButton(
                text = "Continue later",
                onClick = onContinueLater,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "You can finish setup anytime from Settings.",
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
                text = if (granted) "Granted" else "Needed",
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
