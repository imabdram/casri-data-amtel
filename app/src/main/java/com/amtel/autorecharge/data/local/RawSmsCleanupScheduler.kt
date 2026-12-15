package com.amtel.autorecharge.data.local

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RawSmsCleanupScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val workManager by lazy { WorkManager.getInstance(context) }

    fun schedule() {
        val immediate = OneTimeWorkRequestBuilder<RawSmsCleanupWorker>().build()
        workManager.enqueueUniqueWork(
            ONE_TIME_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            immediate
        )

        val periodic = PeriodicWorkRequestBuilder<RawSmsCleanupWorker>(
            CLEANUP_INTERVAL_HOURS,
            TimeUnit.HOURS
        ).build()
        workManager.enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            periodic
        )
    }

    companion object {
        const val ONE_TIME_WORK_NAME = "raw-sms-cleanup-once"
        const val PERIODIC_WORK_NAME = "raw-sms-cleanup-periodic"
        const val CLEANUP_INTERVAL_HOURS = 24L
    }
}
