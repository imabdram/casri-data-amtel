package com.amtel.autorecharge.domain.repository

import com.amtel.autorecharge.data.local.entity.IgnoredNumberEntity
import kotlinx.coroutines.flow.Flow

interface IgnoredNumberRepository {
    fun getAll(): Flow<List<IgnoredNumberEntity>>
    suspend fun getByNumber(number: String): IgnoredNumberEntity?
    suspend fun insert(entity: IgnoredNumberEntity)
    suspend fun delete(entity: IgnoredNumberEntity)
}
