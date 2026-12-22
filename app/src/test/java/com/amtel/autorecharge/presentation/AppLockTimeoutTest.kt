package com.amtel.autorecharge.presentation

import com.amtel.autorecharge.data.local.SettingsDataStore
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockTimeoutTest {

    @Test
    fun `recent interaction keeps the app unlocked`() {
        assertFalse(
            AppLockTimeout.isExpired(lastInteractionAtMs = 1_000, nowMs = 60_000, timeoutMs = 120_000)
        )
    }

    @Test
    fun `idle time at the timeout locks the app`() {
        assertTrue(
            AppLockTimeout.isExpired(lastInteractionAtMs = 1_000, nowMs = 121_000, timeoutMs = 120_000)
        )
    }

    @Test
    fun `idle time beyond the timeout locks the app`() {
        assertTrue(
            AppLockTimeout.isExpired(lastInteractionAtMs = 0, nowMs = 120_001, timeoutMs = 120_000)
        )
    }

    @Test
    fun `shorter timeout locks sooner`() {
        assertFalse(
            AppLockTimeout.isExpired(lastInteractionAtMs = 0, nowMs = 4_999, timeoutMs = 5_000)
        )
        assertTrue(
            AppLockTimeout.isExpired(lastInteractionAtMs = 0, nowMs = 5_000, timeoutMs = 5_000)
        )
    }

    @Test
    fun `pin that has not loaded yet cannot unlock the app`() {
        org.junit.Assert.assertNull(AppLockTimeout.initialUnlocked(null))
    }

    @Test
    fun `initial state follows the stored pin`() {
        org.junit.Assert.assertEquals(true, AppLockTimeout.initialUnlocked(""))
        org.junit.Assert.assertEquals(false, AppLockTimeout.initialUnlocked("1234"))
    }

    @Test
    fun `an unreadable stored pin keeps the app locked`() {
        val unreadable = SettingsDataStore.APP_LOCK_PIN_UNREADABLE
        org.junit.Assert.assertEquals(false, AppLockTimeout.initialUnlocked(unreadable))
        assertTrue(AppLockTimeout.shouldShowLock(unreadable, unlocked = false))
    }

    @Test
    fun `lock covers the ui when a pin is configured and the app is locked`() {
        assertFalse(AppLockTimeout.shouldShowLock(null, unlocked = false))
        assertFalse(AppLockTimeout.shouldShowLock("", unlocked = false))
        assertTrue(AppLockTimeout.shouldShowLock("1234", unlocked = false))
        assertFalse(AppLockTimeout.shouldShowLock("1234", unlocked = true))
    }

    @Test
    fun `turned off app lock never covers the ui`() {
        assertFalse(
            AppLockTimeout.shouldShowLock("1234", unlocked = false, enabled = false)
        )
    }
}
