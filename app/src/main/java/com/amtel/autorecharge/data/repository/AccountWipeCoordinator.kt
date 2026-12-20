package com.amtel.autorecharge.data.repository

import android.util.Log
import com.amtel.autorecharge.data.local.AppDatabase
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.data.online.OnlineSessionStore
import com.amtel.autorecharge.domain.automation.AccountAutomationCoordinator
import com.amtel.autorecharge.service.UssdQueueManager
import dagger.Lazy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.KeyStore
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Erases this phone after its device registration was removed.
 *
 * Removal first stops everything (master switch off, service stopped, session cleared).
 * The erase itself waits until queued, sending, or awaiting-confirmation recharge work has
 * settled, so a sent USSD request is never lost from the records mid-flight. The pending flag
 * is persisted, so a process death resumes the wipe on the next app start.
 */
@Singleton
class AccountWipeCoordinator @Inject constructor(
    private val database: AppDatabase,
    private val settings: SettingsDataStore,
    private val sessionStore: OnlineSessionStore,
    private val automation: AccountAutomationCoordinator,
    private val queueManager: Lazy<UssdQueueManager>
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val retrying = AtomicBoolean(false)

    /** Stops all automation, then erases local data once in-flight work settles. */
    suspend fun requestDeviceRemovalWipe() {
        settings.setWipeReason(WIPE_REASON_DEVICE_REMOVED)
        settings.setPendingWipe(true)
        automation.signOut().onFailure { error ->
            Log.w(TAG, "Could not fully stop automation before wipe: ${error.javaClass.simpleName}")
        }
        startRetryLoop()
    }

    /** Resumes a wipe that was interrupted by a process death. */
    fun resumePendingWipe() {
        scope.launch {
            if (!settings.pendingWipe.first()) return@launch
            startRetryLoop()
        }
    }

    private fun startRetryLoop() {
        if (!retrying.compareAndSet(false, true)) return
        scope.launch {
            try {
                // Let the caller (a sync attempt) unwind before touching the database.
                delay(FIRST_RETRY_DELAY_MS)
                repeat(MAX_ATTEMPTS) {
                    if (tryWipe()) return@launch
                    delay(RETRY_DELAY_MS)
                }
            } finally {
                retrying.set(false)
            }
        }
    }

    /** Erases everything when allowed. Returns false while work is still in flight. */
    suspend fun tryWipe(): Boolean = mutex.withLock {
        if (!settings.pendingWipe.first()) return false
        if (database.transactionDao().countPendingRechargeWork() > 0) {
            settings.setMasterSwitch(false)
            // Force the queue's startup recovery: it fails SENDING rows, reschedules the
            // SENT confirmation timeout, and drains QUEUED rows (which cannot send while
            // the switch is off). The retry loop wipes once that work settles.
            queueManager.get()
            return false
        }
        database.clearAllTables()
        settings.clearAll()
        // Defaults would turn automation back on; a wiped phone stays paused.
        settings.setMasterSwitch(false)
        settings.setWipeReason(WIPE_REASON_DEVICE_REMOVED)
        sessionStore.clear()
        deleteKeystoreKeys()
        Log.i(TAG, "Local data erased after device removal")
        true
    }

    private fun deleteKeystoreKeys() {
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
            listOf(SettingsDataStore.PIN_KEY_ALIAS, OnlineSessionStore.KEY_ALIAS).forEach { alias ->
                runCatching { keyStore.deleteEntry(alias) }
            }
        }.onFailure { error ->
            Log.w(TAG, "Could not delete keystore keys: ${error.javaClass.simpleName}")
        }
    }

    companion object {
        const val WIPE_REASON_DEVICE_REMOVED =
            "This phone was removed from its account, so local data on it was erased. " +
                "An administrator must authorize it again before you can sign in and restore the account's records."
        private const val TAG = "AccountWipe"
        private const val ANDROID_KEY_STORE = "AndroidKeyStore"
        private const val FIRST_RETRY_DELAY_MS = 1_000L
        private const val RETRY_DELAY_MS = 10_000L
        private const val MAX_ATTEMPTS = 60
    }
}
