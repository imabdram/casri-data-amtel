package com.amtel.autorecharge.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.amtel.autorecharge.data.local.entity.CustomerSyncStateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerSyncStateDao {
    @Query("SELECT * FROM customer_sync_state WHERE id = 1 LIMIT 1")
    fun observe(): Flow<CustomerSyncStateEntity?>

    @Query("SELECT * FROM customer_sync_state WHERE id = 1 LIMIT 1")
    suspend fun get(): CustomerSyncStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(state: CustomerSyncStateEntity)

    @Query(
        """
        UPDATE customer_sync_state
        SET cursor = :cursor, lastSuccessfulSyncAt = :lastSuccessfulSyncAt
        WHERE id = 1
        """
    )
    suspend fun updateCursor(cursor: Long, lastSuccessfulSyncAt: Long)

    @Query("DELETE FROM customer_sync_state")
    suspend fun clear()
}
