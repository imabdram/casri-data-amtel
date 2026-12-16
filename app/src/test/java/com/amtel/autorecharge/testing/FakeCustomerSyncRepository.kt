package com.amtel.autorecharge.testing

import com.amtel.autorecharge.domain.repository.CustomerSyncAttempt
import com.amtel.autorecharge.domain.repository.CustomerSyncRepository
import com.amtel.autorecharge.domain.repository.CustomerSyncUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class FakeCustomerSyncRepository : CustomerSyncRepository {
    val stateFlow = MutableStateFlow(CustomerSyncUiState())
    override val state: StateFlow<CustomerSyncUiState> = stateFlow
    var syncCalls = 0

    override suspend fun syncNow(): CustomerSyncAttempt {
        syncCalls++
        return CustomerSyncAttempt.SUCCESS
    }

    override suspend fun pendingCount(): Int = 0
    override suspend fun accountDataOwner(): String? = null
    override suspend fun activateAccount(accountId: String, deviceId: String) = Unit
    override suspend fun switchAccount(accountId: String, deviceId: String) = Unit
}
