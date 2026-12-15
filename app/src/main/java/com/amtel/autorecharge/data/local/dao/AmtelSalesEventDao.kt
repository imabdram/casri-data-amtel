package com.amtel.autorecharge.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.amtel.autorecharge.data.local.entity.AmtelSalesEventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AmtelSalesEventDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(event: AmtelSalesEventEntity): Long

    @Query("SELECT COALESCE(SUM(CASE WHEN isReversal = 1 THEN -amount ELSE amount END), 0.0) FROM amtel_sales_events WHERE timestamp >= :startOfDay")
    fun observeTodaySales(startOfDay: Long): Flow<Double>

    @Query("DELETE FROM amtel_sales_events")
    suspend fun deleteAll()
}
