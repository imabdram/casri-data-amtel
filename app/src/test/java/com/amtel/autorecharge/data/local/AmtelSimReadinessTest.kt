package com.amtel.autorecharge.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AmtelSimReadinessTest {
    @Test
    fun distinguishesNoSelectionFromAmtelSimNotOnDevice() {
        assertEquals("No Amtel SIM selected", AmtelSimReadiness.status(-1, false))
        assertEquals("Amtel SIM is not on this device", AmtelSimReadiness.status(-1, true))
        assertFalse(AmtelSimReadiness.isReady(-1, false))
        assertFalse(AmtelSimReadiness.isReady(4, true))
        assertTrue(AmtelSimReadiness.isReady(4, false))
    }

    @Test
    fun detectedSubscriptionListRejectsRemovedSim() {
        assertTrue(AmtelSimReadiness.isReady(4, false, setOf(4, 5)))
        assertFalse(AmtelSimReadiness.isReady(4, false, setOf(5)))
        assertEquals(
            "Selected Amtel SIM is no longer detected",
            AmtelSimReadiness.status(4, false, setOf(5))
        )
    }
}
