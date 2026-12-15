package com.amtel.autorecharge.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.amtel.autorecharge.data.local.entity.IgnoredNumberEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface IgnoredNumberDao {

    @Query("SELECT * FROM ignored_numbers ORDER BY ignoredAt DESC")
    fun getAll(): Flow<List<IgnoredNumberEntity>>

    @Query("SELECT * FROM ignored_numbers WHERE normalizedNumber = :number LIMIT 1")
    suspend fun getByNumber(number: String): IgnoredNumberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: IgnoredNumberEntity)

    @Delete
    suspend fun delete(entity: IgnoredNumberEntity)

    @Query("DELETE FROM ignored_numbers")
    suspend fun deleteAll()
}
