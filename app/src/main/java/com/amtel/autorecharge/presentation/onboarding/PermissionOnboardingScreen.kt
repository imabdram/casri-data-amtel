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
import com.amtel.autorecharge.presentation.components.BackgroundOperationGuidance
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
    val batteryOptimizationIgnored: Boolean = false,
    val ussdDialogAccessibilityEnabled: Boolean = false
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
 * Amtel SIM -> Amtel PIN -> overlay.
 */
@Composable
fun PermissionOnboardingScreen(
    status: OnboardingStatus,
    onRequestSms: () -> Unit,
    onRequestPhone: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenBatterySettings: () -> Boolean,
    onContinueLater: () -> Unit,
    onFinish: () -> Unit,
    setup: OnboardingSetupState = OnboardingSetupState(),
    simOptions: List<OnboardingSimOption> = emptyList(),
    pinDraft: String = "",
    onPinDraftChange: (String) -> Unit = {},
    onSkipPin: () -> Unit = {},
    onEnableOverlay: () -> Unit = {},
    onOpenAccessibilitySettings: () -> Unit = {},
    onReloadSims: () -> Unit = {},
    onSelectAmtelSim: (Int) -> Unit = {},
    onAmtelNotOnDeviceChange: (Boolean) -> Unit = {},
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

            // 1. Amtel SIM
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
                    if (!status.phoneGranted) {
                        Text(
                            "Phone access is needed to detect the SIMs on this phone.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        CasriSecondaryButton(
                            text = "Allow phone access",
                            onClick = onRequestPhone,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            "No active SIMs were detected. Check that a SIM is inserted, then reload.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        CasriSecondaryButton(
                            text = "Reload SIMs",
                            onClick = onReloadSims,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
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

            // 2. Amtel PIN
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
                                else -> "PIN saves automatically when it is valid."
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (!setup.pinConfigured && !setup.pinSkipped) {
                    TextButton(onClick = onSkipPin) {
                        Text("Continue without PIN (interactive USSD)")
                    }
                }
            }

            // 3. Overlay permission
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
                title = "USSD dialog confirmation (optional)",
                description = "Reads the USSD result dialog to confirm a recharge before the SMS arrives, then clicks OK. Turn it on in Android Settings → Accessibility → casri data amtel. It does nothing until the recharge queue arms a transaction.",
                granted = status.ussdDialogAccessibilityEnabled,
                actionLabel = "Open accessibility settings",
                onAction = onOpenAccessibilitySettings,
                required = false
            )
            CasriCard {
                BackgroundOperationGuidance(
                    batteryExempt = status.batteryOptimizationIgnored,
                    onOpenBatterySettings = onOpenBatterySettings
                )
            }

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
    onAction: () -> Unit,
    required: Boolean = true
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
                text = when {
                    granted -> "Granted"
                    required -> "Needed"
                    else -> "Optional"
                },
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
