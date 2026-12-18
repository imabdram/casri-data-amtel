package com.amtel.autorecharge.domain.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationReadinessTest {

    private val readyInputs = AutomationReadinessInputs(
        masterSwitchOn = true,
        smsAccessGranted = true,
        amtelSimReady = true,
        callPhoneGranted = true,
        overlayEnabled = false,
        overlayGranted = false,
        notificationsRequired = true,
        notificationsGranted = true,
        batteryOptimizationIgnored = true
    )

    @Test
    fun `master off is paused even when everything else is satisfied`() {
        val result = AutomationReadinessEvaluator.evaluate(readyInputs.copy(masterSwitchOn = false))

        assertEquals(AutomationReadinessStatus.PAUSED, result.status)
    }

    @Test
    fun `missing call phone is action needed`() {
        val result = AutomationReadinessEvaluator.evaluate(readyInputs.copy(callPhoneGranted = false))

        assertEquals(AutomationReadinessStatus.ACTION_NEEDED, result.status)
        assertTrue(AutomationRequirement.CALL_PHONE in result.missing)
    }

    @Test
    fun `overlay permission does not block when overlay is disabled`() {
        val result = AutomationReadinessEvaluator.evaluate(
            readyInputs.copy(overlayEnabled = false, overlayGranted = false)
        )

        assertFalse(AutomationRequirement.OVERLAY in result.missing)
        assertEquals(AutomationReadinessStatus.READY, result.status)
    }

    @Test
    fun `overlay permission blocks when overlay is enabled and missing`() {
        val result = AutomationReadinessEvaluator.evaluate(
            readyInputs.copy(overlayEnabled = true, overlayGranted = false)
        )

        assertEquals(AutomationReadinessStatus.ACTION_NEEDED, result.status)
        assertTrue(AutomationRequirement.OVERLAY in result.missing)
    }

    @Test
    fun `notifications block on api 33 plus when required and missing`() {
        val result = AutomationReadinessEvaluator.evaluate(
            readyInputs.copy(notificationsRequired = true, notificationsGranted = false)
        )

        assertEquals(AutomationReadinessStatus.ACTION_NEEDED, result.status)
        assertTrue(AutomationRequirement.NOTIFICATIONS in result.missing)
    }

    @Test
    fun `notifications are not missing on older api where they are not required`() {
        val result = AutomationReadinessEvaluator.evaluate(
            readyInputs.copy(notificationsRequired = false, notificationsGranted = false)
        )

        assertFalse(AutomationRequirement.NOTIFICATIONS in result.missing)
        assertEquals(AutomationReadinessStatus.READY, result.status)
    }

    @Test
    fun `battery exemption alone never makes automation ready`() {
        val result = AutomationReadinessEvaluator.evaluate(
            AutomationReadinessInputs(masterSwitchOn = true, batteryOptimizationIgnored = true)
        )

        assertEquals(AutomationReadinessStatus.ACTION_NEEDED, result.status)
        assertFalse(result.isReady)
        assertFalse(AutomationRequirement.BATTERY_OPTIMIZATION in result.missing)
    }

    @Test
    fun `battery optimization being on is action needed`() {
        val result = AutomationReadinessEvaluator.evaluate(
            readyInputs.copy(batteryOptimizationIgnored = false)
        )

        assertEquals(AutomationReadinessStatus.ACTION_NEEDED, result.status)
        assertTrue(AutomationRequirement.BATTERY_OPTIMIZATION in result.missing)
    }

    @Test
    fun `sim not ready is action needed`() {
        val result = AutomationReadinessEvaluator.evaluate(readyInputs.copy(amtelSimReady = false))

        assertEquals(AutomationReadinessStatus.ACTION_NEEDED, result.status)
        assertTrue(AutomationRequirement.AMTEL_SIM in result.missing)
    }

    @Test
    fun `all requirements satisfied is ready`() {
        val result = AutomationReadinessEvaluator.evaluate(readyInputs)

        assertEquals(AutomationReadinessStatus.READY, result.status)
        assertTrue(result.missing.isEmpty())
        assertTrue(result.isReady)
    }

    @Test
    fun `default inputs are never ready`() {
        val defaults = AutomationReadinessEvaluator.evaluate(AutomationReadinessInputs())

        assertEquals(AutomationReadinessStatus.PAUSED, defaults.status)
        assertFalse(defaults.isReady)
        assertEquals(AutomationReadiness.UNCHECKED.status, defaults.status)
    }

    @Test
    fun `master on with otherwise unknown defaults is action needed not ready`() {
        val result = AutomationReadinessEvaluator.evaluate(
            AutomationReadinessInputs(masterSwitchOn = true)
        )

        assertEquals(AutomationReadinessStatus.ACTION_NEEDED, result.status)
        assertFalse(result.isReady)
    }
}
