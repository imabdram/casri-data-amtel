package com.amtel.autorecharge.domain.automation

/**
 * Pure decisions for the "Background operation" guidance shared by onboarding and Settings.
 *
 * Battery-optimization exemption helps Android deliver background work, but it is not a
 * guarantee: manufacturer policies, Doze, and carrier/device USSD behavior still apply.
 */
enum class BatteryOptimizationState { UNRESTRICTED, RESTRICTED, UNKNOWN }

/** Ordered places to try when opening battery settings. */
enum class BatterySettingsAction { REQUEST_EXEMPTION, BATTERY_OPTIMIZATION_LIST, APP_DETAILS }

enum class BatterySettingsOutcome { OPENED, SHOW_MANUAL_INSTRUCTIONS }

object BackgroundOperationPolicy {

    fun batteryState(exempt: Boolean?): BatteryOptimizationState = when (exempt) {
        true -> BatteryOptimizationState.UNRESTRICTED
        false -> BatteryOptimizationState.RESTRICTED
        null -> BatteryOptimizationState.UNKNOWN
    }

    /**
     * `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` and the battery-optimization list exist
     * from API 23; app details is the always-available fallback on every supported level.
     */
    fun settingsActions(apiLevel: Int): List<BatterySettingsAction> = buildList {
        if (apiLevel >= 23) {
            add(BatterySettingsAction.REQUEST_EXEMPTION)
            add(BatterySettingsAction.BATTERY_OPTIMIZATION_LIST)
        }
        add(BatterySettingsAction.APP_DETAILS)
    }

    fun outcome(started: Boolean): BatterySettingsOutcome =
        if (started) BatterySettingsOutcome.OPENED else BatterySettingsOutcome.SHOW_MANUAL_INSTRUCTIONS
}
