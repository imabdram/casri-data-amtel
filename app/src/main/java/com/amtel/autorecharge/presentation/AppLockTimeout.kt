package com.amtel.autorecharge.presentation

/**
 * Decides when the app lock should re-engage after the operator stops interacting with the
 * app. The same inactivity window applies while the app stays open and while it is in the
 * background, so a quick app switch does not force the PIN screen.
 */
object AppLockTimeout {

    fun isExpired(lastInteractionAtMs: Long, nowMs: Long, timeoutMs: Long): Boolean =
        nowMs - lastInteractionAtMs >= timeoutMs

    /**
     * Initial unlock state for a freshly started screen. `storedPin` is null until the
     * encrypted PIN has been read, so a cold start never unlocks before that value is known.
     * Returns null while loading, otherwise whether the app starts unlocked.
     */
    fun initialUnlocked(storedPin: String?): Boolean? = storedPin?.let { it.isBlank() }

    /** Whether the full-screen lock must cover the UI right now. */
    fun shouldShowLock(
        storedPin: String?,
        unlocked: Boolean,
        enabled: Boolean = true
    ): Boolean = enabled && storedPin != null && storedPin.isNotBlank() && !unlocked
}
