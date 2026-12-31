package com.amtel.autorecharge.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.paging.PagingSource
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.model.TransactionListItem
import com.amtel.autorecharge.data.local.model.TransactionStatusCounts
import com.amtel.autorecharge.domain.model.TransactionStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    /**
     * Lightweight paged history with optional status filter, search and date range.
     * Raw SMS text and USSD payloads are deliberately excluded from the projection.
     */
    @Query(
        """
        SELECT id, customerId, customerName, payingNumber, rechargeNumber, amount, plan, status, timestamp, errorMessage
        FROM transactions
        WHERE timestamp >= :fromTimestamp
          AND timestamp <= :toTimestamp
          AND (
            :statusFilter = 'ALL'
            OR (:statusFilter = 'CONFIRMED' AND status = 'CONFIRMED')
            OR (:statusFilter = 'PENDING' AND status IN ('SENT', 'SENDING', 'QUEUED'))
            OR (:statusFilter = 'FAILED' AND status IN ('FAILED', 'UNCERTAIN', 'INVALID_AMOUNT', 'MANUAL_REVIEW', 'DISMISSED'))
          )
          AND (
            :search = ''
            OR rechargeNumber LIKE '%' || :search || '%'
            OR payingNumber LIKE '%' || :search || '%'
            OR customerName LIKE '%' || :search || '%'
            OR CAST(id AS TEXT) LIKE '%' || :search || '%'
          )
        ORDER BY timestamp DESC
        """
    )
    fun searchHistory(
        search: String,
        statusFilter: String,
        fromTimestamp: Long,
        toTimestamp: Long
    ): PagingSource<Int, TransactionListItem>

    @Query(
        """
        SELECT
            COUNT(*) AS allCount,
            COALESCE(SUM(CASE WHEN status = 'CONFIRMED' THEN 1 ELSE 0 END), 0) AS confirmedCount,
            COALESCE(SUM(CASE WHEN status IN ('SENT', 'SENDING', 'QUEUED') THEN 1 ELSE 0 END), 0) AS pendingCount,
            COALESCE(SUM(CASE WHEN status IN ('FAILED', 'UNCERTAIN', 'INVALID_AMOUNT', 'MANUAL_REVIEW', 'DISMISSED') THEN 1 ELSE 0 END), 0) AS failedCount
        FROM transactions
        """
    )
    fun observeStatusCounts(): Flow<TransactionStatusCounts>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun getAll(): Flow<List<TransactionEntity>>

    // Startup recovery only manages work this phone originated. Rows written by another
    // device's sync event are read-only history and must never send USSD here.
    @Query("SELECT * FROM transactions WHERE status = 'QUEUED' AND remoteApplied = 0 ORDER BY timestamp ASC")
    suspend fun getQueued(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE status = 'SENDING' AND remoteApplied = 0 ORDER BY timestamp ASC")
    suspend fun getSending(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE status = 'SENT' AND remoteApplied = 0 ORDER BY sentAt ASC")
    suspend fun getSent(): List<TransactionEntity>

    @Query("UPDATE transactions SET sentAt = :sentAt WHERE id = :id AND status = 'SENT' AND sentAt IS NULL")
    suspend fun setSentAtIfMissing(id: Long, sentAt: Long): Int

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<TransactionEntity?>

    /** Atomic retry gate: only eligible statuses can return to the queue. */
    @Query(
        """
        UPDATE transactions
        SET status = 'QUEUED', errorMessage = NULL, sentAt = NULL, remoteApplied = 0
        WHERE id = :id AND status IN ('FAILED', 'UNCERTAIN', 'MANUAL_REVIEW')
        """
    )
    suspend fun claimForRetry(id: Long): Int

    /** Atomic consumer claim so duplicate queue entries or confirmed rows never send again. */
    @Query("UPDATE transactions SET status = 'SENDING' WHERE id = :id AND status = 'QUEUED'")
    suspend fun markSendingIfQueued(id: Long): Int

    /** Only transition active in-flight rows so late errors never overwrite CONFIRMED or DISMISSED. */
    @Query(
        """
        UPDATE transactions
        SET status = :status, errorMessage = :errorMessage
        WHERE id = :id AND status IN ('QUEUED', 'SENDING')
        """
    )
    suspend fun updateStatusIfInFlight(
        id: Long,
        status: TransactionStatus,
        errorMessage: String? = null
    ): Int

    /** An explicit user retry makes a synced row local in-flight work again. */
    @Query("UPDATE transactions SET remoteApplied = 0 WHERE id = :id")
    suspend fun clearRemoteApplied(id: Long)

    @Query("SELECT * FROM transactions WHERE syncId = :syncId LIMIT 1")
    suspend fun getBySyncId(syncId: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE uniqueKey = :key LIMIT 1")
    suspend fun getByUniqueKey(key: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE fingerprint = :fingerprint AND fingerprint != '' LIMIT 1")
    suspend fun getByFingerprint(fingerprint: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE amtelConfirmationRef = :ref LIMIT 1")
    suspend fun getByConfirmationRef(ref: String): TransactionEntity?

    @Query(
        """
        SELECT * FROM transactions
        WHERE rechargeNumber = :rechargeNumber
          AND amount = :amount
          AND status IN ('FAILED', 'UNCERTAIN', 'MANUAL_REVIEW')
          AND timestamp >= :since
        ORDER BY timestamp DESC
        LIMIT 1
        """
    )
    suspend fun findRecentFailedByRechargeAndAmount(
        rechargeNumber: String,
        amount: Double,
        since: Long
    ): TransactionEntity?

    @Query(
        """
        SELECT * FROM transactions 
        WHERE status IN ('SENDING', 'SENT', 'UNCERTAIN')
          AND rechargeNumber = :rechargeNumber 
          AND amount = :amount
        ORDER BY timestamp DESC 
        LIMIT 1
        """
    )
    suspend fun findPendingByRechargeAndAmount(
        rechargeNumber: String,
        amount: Double
    ): TransactionEntity?

    @Query(
        """
        SELECT * FROM transactions
        WHERE customerId = :customerId AND deletedAt IS NULL
        ORDER BY timestamp DESC
        LIMIT :limit
        """
    )
    suspend fun getRecentByCustomer(customerId: Long, limit: Int): List<TransactionEntity>

    @Query(
        """
        SELECT * FROM transactions
        WHERE provider = 'MANUAL'
          AND timestamp >= :since
          AND status IN ('QUEUED', 'SENDING', 'SENT', 'CONFIRMED', 'FAILED')
          AND (customerId = :customerId OR payingNumber = :payingNumber)
        ORDER BY timestamp DESC
        LIMIT 1
        """
    )
    suspend fun findRecentManualRecharge(
        customerId: Long,
        payingNumber: String,
        since: Long
    ): TransactionEntity?

    @Query(
        """
        SELECT * FROM transactions 
        WHERE timestamp >= :startOfDay 
        ORDER BY timestamp DESC
        """
    )
    fun getSince(startOfDay: Long): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT
            COALESCE(SUM(CASE WHEN status = 'CONFIRMED' THEN 1 ELSE 0 END), 0) AS todayRecharges,
            COALESCE(SUM(CASE WHEN status = 'CONFIRMED' THEN amount ELSE 0.0 END), 0.0) AS todayTotal,
            COALESCE(SUM(CASE WHEN status IN ('SENT', 'SENDING', 'QUEUED') THEN 1 ELSE 0 END), 0) AS pendingCount,
            COALESCE(SUM(CASE WHEN status IN ('FAILED', 'UNCERTAIN', 'INVALID_AMOUNT', 'MANUAL_REVIEW') THEN 1 ELSE 0 END), 0) AS failedCount
        FROM transactions
        WHERE timestamp >= :startOfDay
        """
    )
    fun observeTodayStats(startOfDay: Long): Flow<DashboardStats>

    @Query(
        """
        SELECT COUNT(*) AS count, COALESCE(SUM(amount), 0.0) AS total FROM transactions 
        WHERE timestamp >= :startOfDay AND status = 'CONFIRMED'
        """
    )
    suspend fun getTodayStats(startOfDay: Long): TodayStats

    @Query("SELECT COUNT(*) FROM transactions WHERE status IN ('FAILED', 'UNCERTAIN', 'INVALID_AMOUNT', 'MANUAL_REVIEW')")
    fun getActionNeededCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM transactions WHERE status IN ('QUEUED', 'SENDING')")
    fun observeQueueLength(): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) AS count, COALESCE(SUM(amount), 0.0) AS total
        FROM transactions
        WHERE timestamp >= :startOfDay
          AND status = 'CONFIRMED'
          AND provider != 'MANUAL'
        """
    )
    suspend fun getTodayAutomaticStats(startOfDay: Long): TodayStats

    @Query("SELECT COUNT(*) FROM transactions WHERE status IN ('QUEUED', 'SENDING', 'SENT')")
    suspend fun countPendingRechargeWork(): Int

    @Query(
        """
        SELECT COUNT(*) AS total,
               COALESCE(SUM(CASE WHEN status = 'CONFIRMED' THEN 1 ELSE 0 END), 0) AS confirmed
        FROM transactions
        WHERE timestamp > :since
        """
    )
    suspend fun getSinceStats(since: Long): SinceStats

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()

    @Query("UPDATE transactions SET rawSms = '' WHERE receivedAt < :cutoff AND rawSms != ''")
    suspend fun clearRawSmsBefore(cutoff: Long): Int

    @Query(
        """
        SELECT customerName, amount, timestamp
        FROM transactions WHERE status = 'CONFIRMED'
        ORDER BY timestamp DESC LIMIT 1
        """
    )
    fun observeLastSuccessfulRecharge(): Flow<LastSuccessfulRecharge?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(transaction: TransactionEntity): Long

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Query(
        """
        UPDATE transactions
        SET status = :status,
            errorMessage = :errorMessage,
            sentAt = CASE WHEN :status = 'QUEUED' THEN NULL ELSE sentAt END
        WHERE id = :id
        """
    )
    suspend fun updateStatus(id: Long, status: TransactionStatus, errorMessage: String? = null)

    @Query(
        """
        UPDATE transactions
        SET status = 'SENT', errorMessage = NULL, sentAt = :sentAt
        WHERE id = :id AND status = 'SENDING'
        """
    )
    suspend fun markSent(id: Long, sentAt: Long): Int

    @Query("UPDATE transactions SET ussdCode = :ussdCode WHERE id = :id")
    suspend fun updateUssdCode(id: Long, ussdCode: String)

    @Query(
        """
        UPDATE transactions
        SET status = 'UNCERTAIN',
            errorMessage = 'Confirmation timeout. Check the Amtel balance before retrying.'
        WHERE id = :id AND status = 'SENT' AND sentAt = :sentAt
        """
    )
    suspend fun markUncertainIfAwaitingConfirmationTimedOut(id: Long, sentAt: Long): Int

    @Query(
        """
        UPDATE transactions 
        SET status = 'CONFIRMED', amtelConfirmationRef = :ref 
        WHERE id = :id
        """
    )
    suspend fun confirm(id: Long, ref: String)

    /** Confirms an in-flight recharge from the USSD result dialog, before the 913 SMS. */
    @Query(
        """
        UPDATE transactions
        SET status = 'CONFIRMED', amtelConfirmationRef = 'USSD_DIALOG', errorMessage = NULL
        WHERE id = :id AND status IN ('SENDING', 'SENT', 'UNCERTAIN')
        """
    )
    suspend fun confirmFromUssdDialog(id: Long): Int

    /** A USSD dialog failure only applies to an in-flight row; CONFIRMED rows are never changed. */
    @Query(
        """
        UPDATE transactions
        SET status = 'FAILED', errorMessage = :message
        WHERE id = :id AND status IN ('SENDING', 'SENT', 'UNCERTAIN')
        """
    )
    suspend fun markDialogFailed(id: Long, message: String): Int

    @Query(
        """
        UPDATE transactions
        SET status = 'UNCERTAIN', errorMessage = :message
        WHERE id = :id AND status IN ('SENDING', 'SENT', 'UNCERTAIN')
        """
    )
    suspend fun markDialogUncertain(id: Long, message: String): Int

    /** Finds a dialog-confirmed recharge that a late 913 SMS should attach to, not duplicate. */
    @Query(
        """
        SELECT * FROM transactions
        WHERE status = 'CONFIRMED'
          AND amtelConfirmationRef = 'USSD_DIALOG'
          AND rechargeNumber = :rechargeNumber
          AND amount = :amount
          AND timestamp >= :since
        ORDER BY timestamp DESC
        LIMIT 1
        """
    )
    suspend fun findDialogConfirmedByRechargeAndAmount(
        rechargeNumber: String,
        amount: Double,
        since: Long
    ): TransactionEntity?

    @Query(
        """
        UPDATE transactions
        SET amtelConfirmationRef = :ref
        WHERE id = :id AND amtelConfirmationRef = 'USSD_DIALOG'
        """
    )
    suspend fun replaceDialogConfirmationRef(id: Long, ref: String): Int

    /** Today's completed and failed transaction counts for the update-in-place summary notification. */
    @Query(
        """
        SELECT
            COALESCE(SUM(CASE WHEN status = 'CONFIRMED' THEN 1 ELSE 0 END), 0) AS completed,
            COALESCE(SUM(CASE WHEN status IN ('FAILED', 'UNCERTAIN', 'INVALID_AMOUNT', 'MANUAL_REVIEW') THEN 1 ELSE 0 END), 0) AS failed
        FROM transactions
        WHERE timestamp >= :startOfDay
        """
    )
    suspend fun getDailyTransactionSummary(startOfDay: Long): DailySummary

    data class DailySummary(
        val completed: Int,
        val failed: Int
    )

    data class TodayStats(
        val count: Int,
        val total: Double
    )

    data class DashboardStats(
        val todayRecharges: Int,
        val todayTotal: Double,
        val pendingCount: Int,
        val failedCount: Int
    )

    data class LastSuccessfulRecharge(
        val customerName: String,
        val amount: Double,
        val timestamp: Long
    )

    data class SinceStats(
        val total: Int,
        val confirmed: Int
    )
}
