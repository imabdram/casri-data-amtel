package com.amtel.autorecharge.data.repository

import com.amtel.autorecharge.data.local.dao.UnknownPaymentDao
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.domain.repository.UnknownPaymentRepository
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UnknownPaymentRepositoryImpl @Inject constructor(
    private val database: com.amtel.autorecharge.data.local.AppDatabase,
    private val unknownPaymentDao: UnknownPaymentDao,
    private val outboxDao: com.amtel.autorecharge.data.local.dao.CustomerSyncOutboxDao
) : UnknownPaymentRepository {

    override fun getActive(): Flow<List<UnknownPaymentEntity>> = unknownPaymentDao.getActive()

    override fun getActiveCount(): Flow<Int> = unknownPaymentDao.getActiveCount()

    override suspend fun countActiveSince(since: Long): Int = withContext(Dispatchers.IO) {
        unknownPaymentDao.countActiveSince(since)
    }

    override suspend fun getByUniqueKey(key: String): UnknownPaymentEntity? =
        withContext(Dispatchers.IO) {
            unknownPaymentDao.getByUniqueKey(key)
        }

    override suspend fun getByFingerprint(fingerprint: String): UnknownPaymentEntity? =
        withContext(Dispatchers.IO) {
            unknownPaymentDao.getByFingerprint(fingerprint)
        }

    override suspend fun insert(payment: UnknownPaymentEntity): Long = withContext(Dispatchers.IO) {
        database.withTransaction {
            val now = System.currentTimeMillis()
            val toSave = payment.copy(updatedAt = if (payment.updatedAt > 0) payment.updatedAt else now)
            val id = unknownPaymentDao.insert(toSave)
            if (id != -1L) {
                val saved = unknownPaymentDao.getById(id) ?: toSave.copy(id = id)
                enqueue(saved)
            }
            id
        }
    }

    override suspend fun update(payment: UnknownPaymentEntity) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val saved = payment.copy(
                updatedAt = System.currentTimeMillis(),
                syncVersion = payment.syncVersion + 1
            )
            unknownPaymentDao.update(saved)
            enqueue(saved)
        }
    }

    override suspend fun dismiss(id: Long) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val current = unknownPaymentDao.getById(id) ?: return@withTransaction
            val saved = current.copy(
                isDismissed = true,
                updatedAt = System.currentTimeMillis(),
                syncVersion = current.syncVersion + 1
            )
            unknownPaymentDao.update(saved)
            enqueue(saved)
        }
    }

    override suspend fun restore(id: Long) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val current = unknownPaymentDao.getById(id) ?: return@withTransaction
            val saved = current.copy(
                isDismissed = false,
                updatedAt = System.currentTimeMillis(),
                syncVersion = current.syncVersion + 1
            )
            unknownPaymentDao.update(saved)
            enqueue(saved)
        }
    }

    override suspend fun delete(id: Long) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val current = unknownPaymentDao.getById(id) ?: return@withTransaction
            val now = System.currentTimeMillis()
            val saved = current.copy(deletedAt = now, updatedAt = now, syncVersion = current.syncVersion + 1)
            unknownPaymentDao.update(saved)
            enqueue(saved)
        }
    }

    private suspend fun enqueue(payment: UnknownPaymentEntity) {
        com.amtel.autorecharge.data.sync.SyncEventOutbox.enqueue(
            outboxDao = outboxDao,
            entityType = com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity.ENTITY_UNKNOWN_PAYMENT,
            entityId = payment.syncId,
            operation = "upsert",
            entityVersion = payment.syncVersion,
            payload = com.amtel.autorecharge.data.repository.CustomerSyncRoomApplier.unknownPaymentPayload(payment)
        )
    }
}
