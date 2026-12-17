package com.amtel.autorecharge.presentation.onboarding

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.domain.ussd.AmtelPinRules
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

/** A detected SIM shown during onboarding. */
data class OnboardingSimOption(val id: Int, val label: String)

/**
 * First-run setup checklist. Every action is user-triggered: this screen never launches a
 * permission request, settings screen, USSD call, SMS, or recharge on its own.
 *
 * Steps are always shown in [OnboardingSetupStep] order:
 * overlay -> Amtel SIM -> payment SMS SIM -> Amtel PIN.
 */
@Composable
fun PermissionOnboardingScreen(
    status: OnboardingStatus,
    onRequestSms: () -> Unit,
    onRequestPhone: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onContinueLater: () -> Unit,
    onFinish: () -> Unit,
    setup: OnboardingSetupState = OnboardingSetupState(),
    simOptions: List<OnboardingSimOption> = emptyList(),
    paymentSmsSubscriptionId: Int = SettingsDataStore.PAYMENT_SMS_BOTH_SIMS,
    pinDraft: String = "",
    onPinDraftChange: (String) -> Unit = {},
    onSavePin: () -> Unit = {},
    onSkipPin: () -> Unit = {},
    onEnableOverlay: () -> Unit = {},
    onSelectAmtelSim: (Int) -> Unit = {},
    onAmtelNotOnDeviceChange: (Boolean) -> Unit = {},
    onSelectPaymentSim: (Int) -> Unit = {}
) {
    val allSet = status.allSatisfied && setup.allStepsSatisfied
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

            if (allSet) {
                CasriCard {
                    Text("All set", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Every setup item is allowed. You can continue to the app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1. Overlay permission
            SetupStep(
                step = OnboardingSetupStep.OVERLAY,
                statusText = if (setup.overlayGranted) "Allowed" else "Not allowed",
                readiness = if (setup.overlayGranted) CasriReadiness.ALLOWED else CasriReadiness.NEEDS_ATTENTION
            ) {
                Text(
                    "Allows the app to show the five-second Cancel recharge window before USSD is sent.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!setup.overlayGranted) {
                    Text(
                        "The countdown overlay is unavailable until this is allowed. Automatic recharge readiness is affected while the overlay setting is on.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    CasriSecondaryButton(
                        text = "Enable overlay permission",
                        onClick = onEnableOverlay,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 2. Amtel SIM
            val amtelLabel = simOptions.firstOrNull { it.id == setup.amtelSubscriptionId }?.label
            SetupStep(
                step = OnboardingSetupStep.AMTEL_SIM,
                statusText = when {
                    setup.amtelSimNotOnDevice -> "Not on this phone"
                    amtelLabel != null -> "Selected: $amtelLabel"
                    else -> "No Amtel SIM selected"
                },
                readiness = if (setup.amtelSimNotOnDevice || amtelLabel == null) {
                    CasriReadiness.NEEDS_ATTENTION
                } else {
                    CasriReadiness.ALLOWED
                }
            ) {
                Text(
                    "Choose the SIM this phone uses to send USSD recharges. USSD recharge is blocked until a valid Amtel SIM is selected, unless you intentionally mark it as not on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (simOptions.isEmpty()) {
                    Text(
                        "No SIMs detected yet. Allow phone access below to load them.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    simOptions.forEach { sim ->
                        ChoiceRow(
                            label = sim.label,
                            selected = !setup.amtelSimNotOnDevice && setup.amtelSubscriptionId == sim.id,
                            onClick = { onSelectAmtelSim(sim.id) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Amtel SIM is not on this device", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "This is different from having no SIM selected.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = setup.amtelSimNotOnDevice,
                        onCheckedChange = onAmtelNotOnDeviceChange
                    )
                }
            }

            // 3. Payment SMS SIM
            val paymentLabel = when (paymentSmsSubscriptionId) {
                SettingsDataStore.PAYMENT_SMS_BOTH_SIMS -> "Both SIMs"
                SettingsDataStore.PAYMENT_SMS_NOT_ON_DEVICE -> "Not on this phone"
                else -> simOptions.firstOrNull { it.id == paymentSmsSubscriptionId }?.label
                    ?: "Selected SIM"
            }
            SetupStep(
                step = OnboardingSetupStep.PAYMENT_SMS_SIM,
                statusText = "Selected: $paymentLabel",
                readiness = CasriReadiness.ALLOWED
            ) {
                Text(
                    "Controls which SIM is monitored for SAHAL, MYCASH, and EVC payment messages.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ChoiceRow(
                    label = "Both SIMs",
                    selected = paymentSmsSubscriptionId == SettingsDataStore.PAYMENT_SMS_BOTH_SIMS,
                    onClick = { onSelectPaymentSim(SettingsDataStore.PAYMENT_SMS_BOTH_SIMS) }
                )
                simOptions.forEach { sim ->
                    ChoiceRow(
                        label = sim.label,
                        selected = paymentSmsSubscriptionId == sim.id,
                        onClick = { onSelectPaymentSim(sim.id) }
                    )
                }
                ChoiceRow(
                    label = "Not on this phone",
                    selected = paymentSmsSubscriptionId == SettingsDataStore.PAYMENT_SMS_NOT_ON_DEVICE,
                    onClick = { onSelectPaymentSim(SettingsDataStore.PAYMENT_SMS_NOT_ON_DEVICE) }
                )
            }

            // 4. Amtel PIN
            var pinVisible by remember { mutableStateOf(false) }
            val pinError = AmtelPinRules.validationError(pinDraft)
            SetupStep(
                step = OnboardingSetupStep.AMTEL_PIN,
                statusText = when {
                    setup.pinConfigured -> "Saved"
                    setup.pinSkipped -> "No PIN (interactive USSD)"
                    else -> "Not set"
                },
                readiness = if (setup.pinConfigured) CasriReadiness.ALLOWED else CasriReadiness.NEEDS_ATTENTION
            ) {
                Text(
                    "The PIN is used to build the USSD command locally. It is encrypted on this phone and is never uploaded during sync.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pinDraft,
                    onValueChange = onPinDraftChange,
                    label = { Text("Amtel PIN (optional)") },
                    singleLine = true,
                    isError = pinDraft.isNotEmpty() && pinError != null,
                    visualTransformation = if (pinVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    trailingIcon = {
                        IconButton(onClick = { pinVisible = !pinVisible }) {
                            Icon(
                                imageVector = if (pinVisible) {
                                    Icons.Outlined.VisibilityOff
                                } else {
                                    Icons.Outlined.Visibility
                                },
                                contentDescription = if (pinVisible) "Hide PIN" else "Show PIN"
                            )
                        }
                    },
                    supportingText = {
                        Text(
                            when {
                                pinDraft.isEmpty() -> "Leave empty to use interactive USSD."
                                pinError != null -> pinError
                                else -> "PIN looks valid. Tap Save PIN to store it."
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                CasriSecondaryButton(
                    text = "Save PIN",
                    onClick = onSavePin,
                    enabled = pinDraft.isNotEmpty() && pinError == null,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!setup.pinConfigured && !setup.pinSkipped) {
                    TextButton(onClick = onSkipPin) {
                        Text("Continue without PIN (interactive USSD)")
                    }
                }
            }

            Spacer(Modifier.height(CasriSpacing.Tight))
            Text("Permissions & background", style = MaterialTheme.typography.titleSmall)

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
            if (allSet) {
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
private fun SetupStep(
    step: OnboardingSetupStep,
    statusText: String,
    readiness: CasriReadiness,
    content: @Composable ColumnScope.() -> Unit
) {
    CasriCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "${step.position}. ${step.title}",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            CasriStatusPill(text = statusText, readiness = readiness)
        }
        content()
    }
}

@Composable
private fun ChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(CasriSpacing.Tight))
        Text(label, style = MaterialTheme.typography.bodyMedium)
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
