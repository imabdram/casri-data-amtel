package com.amtel.autorecharge.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UnknownPaymentDao {

    @Query("SELECT * FROM unknown_payments WHERE isDismissed = 0 AND deletedAt IS NULL ORDER BY timestamp DESC")
    fun getActive(): Flow<List<UnknownPaymentEntity>>

    @Query("SELECT COUNT(*) FROM unknown_payments WHERE isDismissed = 0 AND deletedAt IS NULL")
    fun getActiveCount(): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) FROM unknown_payments
        WHERE timestamp > :since AND isDismissed = 0 AND deletedAt IS NULL
        """
    )
    suspend fun countActiveSince(since: Long): Int

    @Query("SELECT * FROM unknown_payments WHERE uniqueKey = :key LIMIT 1")
    suspend fun getByUniqueKey(key: String): UnknownPaymentEntity?

    @Query("SELECT * FROM unknown_payments WHERE syncId = :syncId LIMIT 1")
    suspend fun getBySyncId(syncId: String): UnknownPaymentEntity?

    @Query("SELECT * FROM unknown_payments WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): UnknownPaymentEntity?

    @Query("SELECT * FROM unknown_payments WHERE fingerprint = :fingerprint AND fingerprint != '' LIMIT 1")
    suspend fun getByFingerprint(fingerprint: String): UnknownPaymentEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(payment: UnknownPaymentEntity): Long

    @Update
    suspend fun update(payment: UnknownPaymentEntity)

    @Query("UPDATE unknown_payments SET isDismissed = 1 WHERE id = :id")
    suspend fun dismiss(id: Long)

    @Query("DELETE FROM unknown_payments WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM unknown_payments")
    suspend fun deleteAll()

    @Query("UPDATE unknown_payments SET rawSms = '' WHERE receivedAt < :cutoff AND rawSms != ''")
    suspend fun clearRawSmsBefore(cutoff: Long): Int
}
