package com.amtel.autorecharge.testing

import com.amtel.autorecharge.domain.repository.CustomerSyncAttempt
import com.amtel.autorecharge.domain.repository.CustomerSyncRepository
import com.amtel.autorecharge.domain.repository.CustomerSyncUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class FakeCustomerSyncRepository : CustomerSyncRepository {
    override val state: StateFlow<CustomerSyncUiState> = MutableStateFlow(CustomerSyncUiState())

    override suspend fun syncNow(): CustomerSyncAttempt = CustomerSyncAttempt.NOT_READY
    override suspend fun pendingCount(): Int = 0
    override suspend fun accountDataOwner(): String? = null
    override suspend fun activateAccount(accountId: String, deviceId: String) = Unit
    override suspend fun switchAccount(accountId: String, deviceId: String) = Unit
}
