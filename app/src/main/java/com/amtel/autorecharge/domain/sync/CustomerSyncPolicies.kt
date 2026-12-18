package com.amtel.autorecharge.domain.sync

import com.amtel.autorecharge.domain.repository.CustomerSyncStatus
import com.amtel.autorecharge.domain.repository.CustomerSyncUiState
import com.amtel.autorecharge.domain.repository.SyncAttentionKind

/**
 * Pure decisions shared by the sync repository and the UI so foreground refreshes stay
 * lightweight and cannot pile up.
 */
object CustomerSyncRefreshPolicy {

    /** Minimum age of the last successful sync before a foreground refresh is worth starting. */
    const val STALE_AFTER_MS = 15_000L

    /** How often the Customers screen re-checks while it is actively visible. */
    const val ACTIVE_REFRESH_INTERVAL_MS = 20_000L

    fun shouldRefresh(state: CustomerSyncUiState, now: Long): Boolean {
        if (!state.canSync || state.status == CustomerSyncStatus.SYNCING) return false
        val last = state.lastSuccessfulSyncAt ?: return true
        return now - last >= STALE_AFTER_MS
    }
}

/** Decides when a local outbox change should start a foreground upload right away. */
object CustomerSyncTriggerPolicy {
    fun shouldTriggerUpload(pending: Int, online: Boolean, sessionEligible: Boolean): Boolean =
        pending > 0 && online && sessionEligible
}

/**
 * Pull pagination safety: only continue when the server filled a page *and* the cursor
 * actually advanced, so a non-advancing server can never cause an infinite pull loop.
 */
object CustomerSyncPullPolicy {
    fun hasMore(
        returnedEvents: Int,
        maxReturnedEvents: Int,
        previousCursor: Long,
        newCursor: Long
    ): Boolean = returnedEvents == maxReturnedEvents && newCursor > previousCursor
}

/**
 * A needs-attention state must not last for the life of the process. A manual retry may
 * re-check any reason except missing build configuration, and a changed session/device
 * identity invalidates the old reason automatically.
 */
object SyncAttentionRecoveryPolicy {
    fun canRetry(kind: SyncAttentionKind?, allowRetry: Boolean): Boolean =
        kind != null && allowRetry && kind != SyncAttentionKind.CONFIGURATION

    fun clearsOnSessionChange(kind: SyncAttentionKind?): Boolean =
        kind != null && kind != SyncAttentionKind.CONFIGURATION
}
