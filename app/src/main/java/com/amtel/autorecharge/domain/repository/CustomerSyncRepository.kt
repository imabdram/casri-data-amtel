package com.amtel.autorecharge.domain.repository

import kotlinx.coroutines.flow.StateFlow

enum class CustomerSyncStatus {
    OFFLINE,
    PENDING,
    SYNCING,
    SYNCED,
    NEEDS_ATTENTION
}

enum class CustomerSyncAttempt {
    SUCCESS,
    RETRY,
    NEEDS_ATTENTION,
    NOT_READY,
    ALREADY_RUNNING
}

/**
 * Why sync stopped and what could recover it. Authentication, a revoked device, and a
 * password change have concrete in-app actions; account access needs an administrator.
 */
enum class SyncAttentionKind {
    AUTHENTICATION,
    DEVICE,
    ACCOUNT_ACCESS,
    PASSWORD_CHANGE,
    INVALID_REQUEST,
    CONFIGURATION
}

data class CustomerSyncUiState(
    val status: CustomerSyncStatus = CustomerSyncStatus.OFFLINE,
    val pendingCount: Int = 0,
    val blockedCount: Int = 0,
    val lastSuccessfulSyncAt: Long? = null,
    val canSync: Boolean = false,
    val attentionKind: SyncAttentionKind? = null,
    val message: String = "Sign in to sync records."
)

interface CustomerSyncRepository {
    val state: StateFlow<CustomerSyncUiState>
    suspend fun syncNow(): CustomerSyncAttempt

    /**
     * Sync from background work. This never requeues quarantined events and never skips the
     * persisted retry backoff.
     */
    suspend fun syncInBackground(): CustomerSyncAttempt = syncNow()

    /**
     * Explicit user recovery for events quarantined by a permanent rejection. Manual Sync
     * alone intentionally leaves blocked events untouched.
     */
    suspend fun retryBlockedEvents(): CustomerSyncAttempt = syncNow()

    /**
     * Re-downloads the whole account history from the server by starting the pull cursor over.
     * Local rows and pending outbox changes are kept; the latest-edit-wins apply rule protects
     * anything newer on this phone.
     */
    suspend fun resyncEverything(): CustomerSyncAttempt = syncNow()

    suspend fun pendingCount(): Int
    suspend fun accountDataOwner(): String?
    suspend fun activateAccount(accountId: String, deviceId: String)
    suspend fun switchAccount(accountId: String, deviceId: String)
}
