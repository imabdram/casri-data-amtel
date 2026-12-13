package com.amtel.autorecharge.data.repository

import com.amtel.autorecharge.data.local.dao.UnknownPaymentDao
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.domain.repository.UnknownPaymentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UnknownPaymentRepositoryImpl @Inject constructor(
    private val unknownPaymentDao: UnknownPaymentDao
) : UnknownPaymentRepository {

    override fun getActive(): Flow<List<UnknownPaymentEntity>> = unknownPaymentDao.getActive()

    override fun getActiveCount(): Flow<Int> = unknownPaymentDao.getActiveCount()

    override suspend fun getByUniqueKey(key: String): UnknownPaymentEntity? =
        withContext(Dispatchers.IO) {
            unknownPaymentDao.getByUniqueKey(key)
        }

    override suspend fun getByFingerprint(fingerprint: String): UnknownPaymentEntity? =
        withContext(Dispatchers.IO) {
            unknownPaymentDao.getByFingerprint(fingerprint)
        }

    override suspend fun insert(payment: UnknownPaymentEntity): Long = withContext(Dispatchers.IO) {
        unknownPaymentDao.insert(payment)
    }

    override suspend fun update(payment: UnknownPaymentEntity) = withContext(Dispatchers.IO) {
        unknownPaymentDao.update(payment)
    }

    override suspend fun dismiss(id: Long) = withContext(Dispatchers.IO) {
        unknownPaymentDao.dismiss(id)
    }

    override suspend fun delete(id: Long) = withContext(Dispatchers.IO) {
        unknownPaymentDao.delete(id)
    }
}
