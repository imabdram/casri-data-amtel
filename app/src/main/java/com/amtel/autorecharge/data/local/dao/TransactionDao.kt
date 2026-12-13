package com.amtel.autorecharge.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.domain.model.TransactionStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun getAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE uniqueKey = :key LIMIT 1")
    suspend fun getByUniqueKey(key: String): TransactionEntity?

    @Query(
        """
        SELECT * FROM transactions 
        WHERE status IN ('SENDING', 'SENT') 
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
        WHERE timestamp >= :startOfDay 
        ORDER BY timestamp DESC
        """
    )
    fun getSince(startOfDay: Long): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT COUNT(*) AS count, COALESCE(SUM(amount), 0.0) AS total FROM transactions 
        WHERE timestamp >= :startOfDay AND status = 'CONFIRMED'
        """
    )
    suspend fun getTodayStats(startOfDay: Long): TodayStats

    @Query("SELECT COUNT(*) FROM transactions WHERE status IN ('FAILED', 'INVALID_AMOUNT')")
    fun getActionNeededCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(transaction: TransactionEntity): Long

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Query("UPDATE transactions SET status = :status, errorMessage = :errorMessage WHERE id = :id")
    suspend fun updateStatus(id: Long, status: TransactionStatus, errorMessage: String? = null)

    @Query(
        """
        UPDATE transactions 
        SET status = 'CONFIRMED', amtelConfirmationRef = :ref 
        WHERE id = :id
        """
    )
    suspend fun confirm(id: Long, ref: String)

    data class TodayStats(
        val count: Int,
        val total: Double
    )
}
