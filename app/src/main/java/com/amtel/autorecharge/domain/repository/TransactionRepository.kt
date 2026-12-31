package com.amtel.autorecharge.domain.repository

import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.model.TransactionListItem
import com.amtel.autorecharge.data.local.model.TransactionStatusCounts
import com.amtel.autorecharge.domain.model.TransactionHistoryFilter
import com.amtel.autorecharge.domain.model.TransactionStatus
import androidx.paging.PagingSource
import kotlinx.coroutines.flow.Flow

interface TransactionRepository {
    data class DashboardStats(
        val todayRecharges: Int,
        val todayTotal: Double,
        val pendingCount: Int,
        val failedCount: Int
    )

    fun getAll(): Flow<List<TransactionEntity>>
    fun searchHistory(
        search: String,
        filter: TransactionHistoryFilter,
        fromTimestamp: Long,
        toTimestamp: Long
    ): PagingSource<Int, TransactionListItem>
    fun observeStatusCounts(): Flow<TransactionStatusCounts>
    suspend fun getQueued(): List<TransactionEntity>
    suspend fun getSending(): List<TransactionEntity>
    suspend fun getSent(): List<TransactionEntity>
    suspend fun setSentAtIfMissing(id: Long, sentAt: Long)
    fun getSince(startOfDay: Long): Flow<List<TransactionEntity>>
    fun observeTodayStats(startOfDay: Long): Flow<DashboardStats>
    suspend fun getById(id: Long): TransactionEntity?
    fun observeById(id: Long): Flow<TransactionEntity?>
    suspend fun claimForRetry(id: Long): Boolean
    suspend fun markSendingIfQueued(id: Long): Boolean
    suspend fun updateStatusIfInFlight(
        id: Long,
        status: TransactionStatus,
        errorMessage: String? = null
    ): Boolean
    suspend fun getBySyncId(syncId: String): TransactionEntity?
    suspend fun getByUniqueKey(key: String): TransactionEntity?
    suspend fun getByFingerprint(fingerprint: String): TransactionEntity?
    suspend fun getByConfirmationRef(ref: String): TransactionEntity?
    suspend fun findRecentFailedByRechargeAndAmount(rechargeNumber: String, amount: Double, since: Long): TransactionEntity?
    suspend fun getRecentByCustomer(customerId: Long, limit: Int): List<TransactionEntity>
    suspend fun findPendingByRechargeAndAmount(rechargeNumber: String, amount: Double): TransactionEntity?
    suspend fun findRecentManualRecharge(customerId: Long, payingNumber: String, since: Long): TransactionEntity?
    data class DailyTransactionSummary(
        val completed: Int,
        val failed: Int
    )

    suspend fun getTodayStats(startOfDay: Long): Pair<Int, Double>
    suspend fun getTodayAutomaticStats(startOfDay: Long): Pair<Int, Double>
    suspend fun getDailyTransactionSummary(startOfDay: Long): DailyTransactionSummary
    fun getActionNeededCount(): Flow<Int>
    fun observeQueueLength(): Flow<Int>
    fun observeLastSuccessfulRecharge(): Flow<LastSuccessfulRecharge?>
    suspend fun insert(transaction: TransactionEntity): Long
    suspend fun update(transaction: TransactionEntity)
    suspend fun updateStatus(id: Long, status: TransactionStatus, errorMessage: String? = null)
    suspend fun markSent(id: Long, sentAt: Long)
    suspend fun updateUssdCode(id: Long, ussdCode: String)
    suspend fun markUncertainIfAwaitingConfirmationTimedOut(id: Long, sentAt: Long): Boolean
    suspend fun confirm(id: Long, ref: String)
    suspend fun confirmFromUssdDialog(id: Long): Boolean
    suspend fun markDialogFailed(id: Long, message: String): Boolean
    suspend fun markDialogUncertain(id: Long, message: String): Boolean
    suspend fun findDialogConfirmedByRechargeAndAmount(
        rechargeNumber: String,
        amount: Double,
        since: Long
    ): TransactionEntity?
    suspend fun replaceDialogConfirmationRef(id: Long, ref: String): Boolean

    data class LastSuccessfulRecharge(
        val customerName: String,
        val amount: Double,
        val timestamp: Long
    )

    data class SinceStats(
        val total: Int,
        val confirmed: Int
    )

    suspend fun getSinceStats(since: Long): SinceStats
}
