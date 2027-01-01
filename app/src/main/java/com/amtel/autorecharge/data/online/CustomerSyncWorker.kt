package com.amtel.autorecharge.data.online

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.amtel.autorecharge.domain.repository.CustomerSyncAttempt
import com.amtel.autorecharge.domain.repository.CustomerSyncRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

class CustomerSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val dependencies = EntryPointAccessors.fromApplication(
            applicationContext,
            CustomerSyncWorkerEntryPoint::class.java
        )
        // Pull/apply website commands first (best effort), then run normal sync.
        runCatching { dependencies.deviceCommandProcessor().pullAndExecute() }
        return when (performBackgroundSync(dependencies.customerSyncRepository())) {
            CustomerSyncAttempt.RETRY -> Result.retry()
            CustomerSyncAttempt.SUCCESS,
            CustomerSyncAttempt.NEEDS_ATTENTION,
            CustomerSyncAttempt.NOT_READY,
            CustomerSyncAttempt.ALREADY_RUNNING -> Result.success()
        }
    }
}

internal suspend fun performBackgroundSync(repository: CustomerSyncRepository): CustomerSyncAttempt =
    repository.syncInBackground()

@EntryPoint
@InstallIn(SingletonComponent::class)
interface CustomerSyncWorkerEntryPoint {
    fun customerSyncRepository(): CustomerSyncRepository
    fun deviceCommandProcessor(): DeviceCommandProcessor
}
