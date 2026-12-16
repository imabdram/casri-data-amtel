package com.amtel.autorecharge.domain.automation

/**
 * One authoritative automation-readiness model shared by Dashboard, Settings, and Automation.
 *
 * This file is pure Kotlin (no Android imports) so it can be unit-tested on the JVM. Callers read
 * the real runtime permission/battery/overlay state (see AndroidAutomationReadiness) and pass it in.
 */

/** Stable identifiers for each requirement that can block automatic recharge. */
enum class AutomationRequirement(val id: String, val label: String) {
    SMS_ACCESS("sms_access", "SMS access"),
    AMTEL_SIM("amtel_sim", "Amtel SIM"),
    CALL_PHONE("call_phone", "Phone permission"),
    OVERLAY("overlay", "Overlay permission"),
    NOTIFICATIONS("notifications", "Notifications"),
    BATTERY_OPTIMIZATION("battery_optimization", "Battery optimization")
}

enum class AutomationReadinessStatus(val label: String) {
    PAUSED("Paused"),
    ACTION_NEEDED("Action needed"),
    READY("Ready")
}

/**
 * Readiness inputs. Every default is the conservative "unknown/not satisfied" value: a default
 * instance must never evaluate to READY.
 */
data class AutomationReadinessInputs(
    val masterSwitchOn: Boolean = false,
    val smsAccessGranted: Boolean = false,
    val amtelSimReady: Boolean = false,
    val callPhoneGranted: Boolean = false,
    val overlayEnabled: Boolean = false,
    val overlayGranted: Boolean = false,
    val notificationsRequired: Boolean = false,
    val notificationsGranted: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false
)

data class AutomationReadiness(
    val status: AutomationReadinessStatus,
    val missing: List<AutomationRequirement>
) {
    val isReady: Boolean get() = status == AutomationReadinessStatus.READY

    companion object {
        /** Conservative placeholder for state that has not been checked yet. Never READY. */
        val UNCHECKED = AutomationReadiness(
            status = AutomationReadinessStatus.PAUSED,
            missing = AutomationRequirement.entries.toList()
        )
    }
}

object AutomationReadinessEvaluator {

    fun evaluate(inputs: AutomationReadinessInputs): AutomationReadiness {
        val missing = buildList {
            if (!inputs.smsAccessGranted) add(AutomationRequirement.SMS_ACCESS)
            if (!inputs.amtelSimReady) add(AutomationRequirement.AMTEL_SIM)
            if (!inputs.callPhoneGranted) add(AutomationRequirement.CALL_PHONE)
            if (inputs.overlayEnabled && !inputs.overlayGranted) add(AutomationRequirement.OVERLAY)
            if (inputs.notificationsRequired && !inputs.notificationsGranted) {
                add(AutomationRequirement.NOTIFICATIONS)
            }
            if (!inputs.batteryOptimizationIgnored) add(AutomationRequirement.BATTERY_OPTIMIZATION)
        }
        val status = when {
            !inputs.masterSwitchOn -> AutomationReadinessStatus.PAUSED
            missing.isNotEmpty() -> AutomationReadinessStatus.ACTION_NEEDED
            else -> AutomationReadinessStatus.READY
        }
        return AutomationReadiness(status = status, missing = missing)
    }
}
