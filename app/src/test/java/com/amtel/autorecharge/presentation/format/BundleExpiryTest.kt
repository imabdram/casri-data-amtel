package com.amtel.autorecharge.presentation.format

import com.amtel.autorecharge.domain.model.PlanType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.concurrent.TimeUnit

class BundleExpiryTest {

    @Test
    fun `Bulaal labels map to their bundle duration`() {
        assertEquals(
            TimeUnit.HOURS.toMillis(36),
            bundleExpiryDurationMs(PlanType.BULAAL, "36h Unl")
        )
        assertEquals(
            TimeUnit.DAYS.toMillis(7),
            bundleExpiryDurationMs(PlanType.BULAAL_LITE, "Weekly Unl")
        )
    }

    @Test
    fun `Tanaad plans have no expiry duration`() {
        assertNull(bundleExpiryDurationMs(PlanType.TANAAD_ZONE_1, "500MB"))
        assertNull(bundleExpiryDurationMs(PlanType.TANAAD_ZONE_2, "700MB"))
    }

    @Test
    fun `remaining time is shown as days and hours`() {
        val now = 1_000_000L
        val expiresAt = now + TimeUnit.HOURS.toMillis(29)

        assertEquals("1 day 5 hours", formatRemainingBundleTime(expiresAt, now))
    }
}
