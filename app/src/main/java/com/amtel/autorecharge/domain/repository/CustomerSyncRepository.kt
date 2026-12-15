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

data class CustomerSyncUiState(
    val status: CustomerSyncStatus = CustomerSyncStatus.OFFLINE,
    val pendingCount: Int = 0,
    val lastSuccessfulSyncAt: Long? = null,
    val canSync: Boolean = false,
    val message: String = "Sign in to sync customer records."
)

interface CustomerSyncRepository {
    val state: StateFlow<CustomerSyncUiState>
    suspend fun syncNow(): CustomerSyncAttempt
    suspend fun pendingCount(): Int
    suspend fun accountDataOwner(): String?
    suspend fun activateAccount(accountId: String, deviceId: String)
    suspend fun switchAccount(accountId: String, deviceId: String)
}
