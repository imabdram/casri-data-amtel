package com.amtel.autorecharge.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BundleDefaultsTest {

    @Test
    fun `bulaal lite accepts the two exception amounts`() {
        assertTrue(BundleDefaults.isValidAmount(PlanType.BULAAL_LITE, 0.25))
        assertTrue(BundleDefaults.isValidAmount(PlanType.BULAAL_LITE, 0.1))
        assertTrue(BundleDefaults.isValidAmount(PlanType.BULAAL_LITE, 0.5))
        assertTrue(BundleDefaults.isValidAmount(PlanType.BULAAL_LITE, 2.0))
        assertFalse(BundleDefaults.isValidAmount(PlanType.BULAAL_LITE, 1.0))
    }

    @Test
    fun `effective plan maps only the two bulaal lite exceptions`() {
        assertEquals(PlanType.BULAAL, BundleDefaults.effectivePlan(PlanType.BULAAL_LITE, 0.25))
        assertEquals(PlanType.TANAAD_ZONE_2, BundleDefaults.effectivePlan(PlanType.BULAAL_LITE, 0.1))
        assertEquals(PlanType.BULAAL_LITE, BundleDefaults.effectivePlan(PlanType.BULAAL_LITE, 0.5))
        assertEquals(PlanType.BULAAL_LITE, BundleDefaults.effectivePlan(PlanType.BULAAL_LITE, 2.0))
        assertEquals(PlanType.BULAAL, BundleDefaults.effectivePlan(PlanType.BULAAL, 0.25))
        assertEquals(PlanType.TANAAD_ZONE_2, BundleDefaults.effectivePlan(PlanType.TANAAD_ZONE_2, 0.1))
    }
}
