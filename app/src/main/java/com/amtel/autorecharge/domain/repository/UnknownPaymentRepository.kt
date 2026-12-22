package com.amtel.autorecharge.domain.repository

import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import kotlinx.coroutines.flow.Flow

interface UnknownPaymentRepository {
    fun getActive(): Flow<List<UnknownPaymentEntity>>
    fun getActiveCount(): Flow<Int>
    suspend fun countActiveSince(since: Long): Int
    suspend fun getByUniqueKey(key: String): UnknownPaymentEntity?
    suspend fun getByFingerprint(fingerprint: String): UnknownPaymentEntity?
    suspend fun insert(payment: UnknownPaymentEntity): Long
    suspend fun update(payment: UnknownPaymentEntity)
    suspend fun dismiss(id: Long)
    suspend fun restore(id: Long)
    suspend fun delete(id: Long)
}
