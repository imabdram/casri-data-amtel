package com.amtel.autorecharge.data.local

import android.content.Context
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.room.withTransaction
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

class RawSmsCleanupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val dependencies = EntryPointAccessors.fromApplication(
            applicationContext,
            RawSmsCleanupWorkerEntryPoint::class.java
        )
        return try {
            clearExpiredRawSms(dependencies.appDatabase())
            Result.success()
        } catch (error: SQLiteException) {
            Log.w(TAG, "Raw SMS cleanup skipped: database error (${error.javaClass.simpleName})")
            Result.success()
        }
    }

    companion object {
        private const val TAG = "RawSmsCleanupWorker"
    }
}

internal suspend fun clearExpiredRawSms(
    database: AppDatabase,
    now: Long = System.currentTimeMillis()
) {
    val cutoff = now - RAW_SMS_RETENTION_MS
    database.withTransaction {
        database.transactionDao().clearRawSmsBefore(cutoff)
        database.unknownPaymentDao().clearRawSmsBefore(cutoff)
    }
}

const val RAW_SMS_RETENTION_MS = 30L * 24 * 60 * 60 * 1000

@EntryPoint
@InstallIn(SingletonComponent::class)
interface RawSmsCleanupWorkerEntryPoint {
    fun appDatabase(): AppDatabase
}
