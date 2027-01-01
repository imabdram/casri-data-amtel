package com.amtel.autorecharge.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.amtel.autorecharge.data.local.entity.DebtEventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DebtEventDao {
    @Query("SELECT * FROM debt_events WHERE customerId = :customerId ORDER BY timestamp DESC, id DESC LIMIT :limit")
    fun observeByCustomer(customerId: Long, limit: Int = 50): Flow<List<DebtEventEntity>>

    @Query("SELECT * FROM debt_events WHERE customerId = :customerId ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun getByCustomer(customerId: Long, limit: Int = 50): List<DebtEventEntity>

    @Insert
    suspend fun insert(event: DebtEventEntity): Long

    @Query("SELECT * FROM debt_events WHERE transactionId = :transactionId AND type IN ('PAYMENT_APPLIED', 'DEBT_CLEARED', 'OVERPAYMENT_TO_REVIEW') LIMIT 1")
    suspend fun findByTransactionId(transactionId: Long): DebtEventEntity?

    @Query("SELECT * FROM debt_events WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DebtEventEntity?

    @Query("SELECT * FROM debt_events WHERE syncId = :syncId LIMIT 1")
    suspend fun getBySyncId(syncId: String): DebtEventEntity?

    @Query("DELETE FROM debt_events")
    suspend fun deleteAll()

    @Query("SELECT * FROM debt_events WHERE reversedEventId = :eventId AND type = 'REVERSAL' LIMIT 1")
    suspend fun findReversalOf(eventId: Long): DebtEventEntity?
}
