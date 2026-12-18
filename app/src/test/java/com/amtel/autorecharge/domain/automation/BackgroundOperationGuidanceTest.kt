package com.amtel.autorecharge.domain.automation

import org.junit.Assert.assertEquals
import org.junit.Test

class BackgroundOperationGuidanceTest {

    @Test
    fun `battery exemption is reported accurately including unknown`() {
        assertEquals(BatteryOptimizationState.UNRESTRICTED, BackgroundOperationPolicy.batteryState(true))
        assertEquals(BatteryOptimizationState.RESTRICTED, BackgroundOperationPolicy.batteryState(false))
        assertEquals(BatteryOptimizationState.UNKNOWN, BackgroundOperationPolicy.batteryState(null))
    }

    @Test
    fun `settings actions follow API level and always keep an app-details fallback`() {
        assertEquals(
            listOf(BatterySettingsAction.APP_DETAILS),
            BackgroundOperationPolicy.settingsActions(apiLevel = 22)
        )
        assertEquals(
            listOf(
                BatterySettingsAction.REQUEST_EXEMPTION,
                BatterySettingsAction.BATTERY_OPTIMIZATION_LIST,
                BatterySettingsAction.APP_DETAILS
            ),
            BackgroundOperationPolicy.settingsActions(apiLevel = 23)
        )
        assertEquals(
            BackgroundOperationPolicy.settingsActions(23),
            BackgroundOperationPolicy.settingsActions(35)
        )
        assertEquals(
            BatterySettingsAction.APP_DETAILS,
            BackgroundOperationPolicy.settingsActions(35).last()
        )
    }

    @Test
    fun `failed settings launch asks for manual instructions instead of failing silently`() {
        assertEquals(
            BatterySettingsOutcome.OPENED,
            BackgroundOperationPolicy.outcome(started = true)
        )
        assertEquals(
            BatterySettingsOutcome.SHOW_MANUAL_INSTRUCTIONS,
            BackgroundOperationPolicy.outcome(started = false)
        )
    }
}
