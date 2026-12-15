package com.amtel.autorecharge.data.online

import com.amtel.autorecharge.domain.repository.CustomerSyncAttempt
import com.amtel.autorecharge.domain.repository.CustomerSyncRepository
import com.amtel.autorecharge.domain.repository.CustomerSyncUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class CustomerSyncWorkerTest {
    @Test
    fun backgroundSyncDelegatesOnceToTheSharedCustomerSyncRepository() = runBlocking {
        var calls = 0
        val repository = object : CustomerSyncRepository {
            override val state = MutableStateFlow(CustomerSyncUiState())
            override suspend fun syncNow(): CustomerSyncAttempt {
                calls++
                return CustomerSyncAttempt.SUCCESS
            }
            override suspend fun pendingCount() = 0
            override suspend fun accountDataOwner(): String? = null
            override suspend fun activateAccount(accountId: String, deviceId: String) = Unit
            override suspend fun switchAccount(accountId: String, deviceId: String) = Unit
        }

        assertEquals(CustomerSyncAttempt.SUCCESS, performBackgroundSync(repository))
        assertEquals(1, calls)
    }
}
