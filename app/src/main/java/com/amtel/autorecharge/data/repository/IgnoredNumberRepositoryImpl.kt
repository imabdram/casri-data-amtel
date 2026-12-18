package com.amtel.autorecharge.data.repository

import com.amtel.autorecharge.data.local.dao.IgnoredNumberDao
import com.amtel.autorecharge.data.local.entity.IgnoredNumberEntity
import com.amtel.autorecharge.domain.repository.IgnoredNumberRepository
import com.amtel.autorecharge.domain.ussd.PhoneNormalizer
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class IgnoredNumberRepositoryImpl @Inject constructor(
    private val database: com.amtel.autorecharge.data.local.AppDatabase,
    private val ignoredNumberDao: IgnoredNumberDao,
    private val outboxDao: com.amtel.autorecharge.data.local.dao.CustomerSyncOutboxDao
) : IgnoredNumberRepository {

    override fun getAll(): Flow<List<IgnoredNumberEntity>> = ignoredNumberDao.getAll()

    override suspend fun getByNumber(number: String): IgnoredNumberEntity? =
        withContext(Dispatchers.IO) {
            ignoredNumberDao.getByNumber(number)
        }

    override suspend fun insert(entity: IgnoredNumberEntity) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val normalized = entity.copy(normalizedNumber = PhoneNormalizer.normalize(entity.normalizedNumber))
            val existing = ignoredNumberDao.getByNumber(normalized.normalizedNumber)
            val saved = if (existing == null) {
                normalized.copy(updatedAt = System.currentTimeMillis())
            } else {
                existing.copy(
                    senderName = normalized.senderName,
                    ignoredAt = normalized.ignoredAt,
                    updatedAt = System.currentTimeMillis(),
                    syncVersion = existing.syncVersion + 1,
                    deletedAt = null
                )
            }
            ignoredNumberDao.insert(saved)
            val row = ignoredNumberDao.getByNumber(saved.normalizedNumber) ?: saved
            enqueue(row)
        }
    }

    override suspend fun delete(entity: IgnoredNumberEntity) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val existing = ignoredNumberDao.getByNumber(entity.normalizedNumber) ?: entity
            val now = System.currentTimeMillis()
            val tombstone = existing.copy(deletedAt = now, updatedAt = now, syncVersion = existing.syncVersion + 1)
            ignoredNumberDao.update(tombstone)
            enqueue(tombstone)
        }
    }

    private suspend fun enqueue(entity: IgnoredNumberEntity) {
        com.amtel.autorecharge.data.sync.SyncEventOutbox.enqueue(
            outboxDao = outboxDao,
            entityType = com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity.ENTITY_IGNORED_NUMBER,
            entityId = entity.syncId,
            operation = "upsert",
            entityVersion = entity.syncVersion,
            payload = com.amtel.autorecharge.data.repository.CustomerSyncRoomApplier.ignoredPayload(entity)
        )
    }
}
