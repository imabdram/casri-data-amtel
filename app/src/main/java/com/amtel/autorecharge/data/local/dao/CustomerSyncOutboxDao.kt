package com.amtel.autorecharge.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity
import com.amtel.autorecharge.data.sync.OutboxCoalescingPolicy
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerSyncOutboxDao {
    @Query(
        """
        SELECT * FROM customer_sync_outbox
        WHERE status IN ('PENDING', 'RETRY') AND nextAttemptAt <= :now
        ORDER BY createdAt ASC, eventId ASC LIMIT :limit
        """
    )
    suspend fun getReady(now: Long, limit: Int): List<CustomerSyncOutboxEntity>

    @Query("SELECT * FROM customer_sync_outbox ORDER BY createdAt ASC, eventId ASC")
    suspend fun getReadyForBackup(): List<CustomerSyncOutboxEntity>

    @Query("SELECT COUNT(*) FROM customer_sync_outbox")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM customer_sync_outbox")
    suspend fun count(): Int

    @Query("SELECT MIN(nextAttemptAt) FROM customer_sync_outbox WHERE status IN ('PENDING', 'RETRY')")
    suspend fun nextAttemptAt(): Long?

    @Query("SELECT COUNT(*) FROM customer_sync_outbox WHERE entityId = :entityId")
    suspend fun countForEntity(entityId: String): Int

    @Query("DELETE FROM customer_sync_outbox WHERE entityId = :entityId")
    suspend fun deleteForEntity(entityId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(event: CustomerSyncOutboxEntity): Long

    @Query("SELECT * FROM customer_sync_outbox WHERE entityId = :entityId")
    suspend fun getForEntity(entityId: String): List<CustomerSyncOutboxEntity>

    @Query("DELETE FROM customer_sync_outbox WHERE eventId IN (:eventIds)")
    suspend fun deleteByIds(eventIds: List<String>)

    /**
     * Stores the newest snapshot for an entity and removes older pending/retrying snapshots
     * that it fully supersedes. Blocked events are kept for explicit recovery.
     */
    @Transaction
    suspend fun coalesceAndInsert(event: CustomerSyncOutboxEntity): Long {
        val superseded = getForEntity(event.entityId)
            .filter {
                OutboxCoalescingPolicy.canSupersede(
                    existingVersion = it.entityVersion,
                    existingStatus = it.status,
                    incomingVersion = event.entityVersion
                )
            }
            .map { it.eventId }
        if (superseded.isNotEmpty()) deleteByIds(superseded)
        return insertIfAbsent(event)
    }

    @Query("DELETE FROM customer_sync_outbox WHERE eventId IN (:eventIds)")
    suspend fun deleteAcknowledged(eventIds: List<String>)

    @Query(
        """
        UPDATE customer_sync_outbox
        SET status = 'RETRY', attempts = attempts + 1, nextAttemptAt = :nextAttemptAt
        WHERE eventId IN (:eventIds) AND status IN ('PENDING', 'RETRY')
        """
    )
    suspend fun scheduleRetry(eventIds: List<String>, nextAttemptAt: Long)

    @Query("UPDATE customer_sync_outbox SET status = 'BLOCKED' WHERE eventId IN (:eventIds)")
    suspend fun markBlocked(eventIds: List<String>)

    @Query("UPDATE customer_sync_outbox SET status = 'PENDING', attempts = 0, nextAttemptAt = 0 WHERE status = 'BLOCKED'")
    suspend fun requeueBlocked()

    /** A manual retry or regained connection should not wait for the exponential backoff. */
    @Query("UPDATE customer_sync_outbox SET status = 'PENDING', attempts = 0, nextAttemptAt = 0 WHERE status = 'RETRY'")
    suspend fun resetRetryBackoff()

    @Query("SELECT COUNT(*) FROM customer_sync_outbox WHERE status = 'BLOCKED'")
    fun observeBlockedCount(): Flow<Int>

    @Query("DELETE FROM customer_sync_outbox")
    suspend fun deleteAll()
}
