package com.amtel.autorecharge.data.repository

import com.amtel.autorecharge.data.local.dao.ExternalRechargeDao
import com.amtel.autorecharge.data.local.entity.ExternalRechargeEntity
import com.amtel.autorecharge.domain.repository.ExternalRechargeRepository
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExternalRechargeRepositoryImpl @Inject constructor(
    private val database: com.amtel.autorecharge.data.local.AppDatabase,
    private val dao: ExternalRechargeDao,
    private val outboxDao: com.amtel.autorecharge.data.local.dao.CustomerSyncOutboxDao
) : ExternalRechargeRepository {

    override suspend fun record(recharge: ExternalRechargeEntity): Long = withContext(Dispatchers.IO) {
        database.withTransaction {
            val now = System.currentTimeMillis()
            val toSave = recharge.copy(updatedAt = if (recharge.updatedAt > 0) recharge.updatedAt else now)
            val id = dao.insert(toSave)
            if (id != -1L) {
                val saved = dao.getByConfirmationRef(toSave.confirmationRef) ?: toSave.copy(id = id)
                com.amtel.autorecharge.data.sync.SyncEventOutbox.enqueue(
                    outboxDao = outboxDao,
                    entityType = com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity.ENTITY_EXTERNAL_RECHARGE,
                    entityId = saved.syncId,
                    operation = "upsert",
                    entityVersion = saved.syncVersion,
                    payload = com.amtel.autorecharge.data.repository.CustomerSyncRoomApplier.externalRechargePayload(saved)
                )
            }
            id
        }
    }

    override suspend fun findRecent(
        rechargeNumber: String,
        amount: Double,
        since: Long
    ): ExternalRechargeEntity? = withContext(Dispatchers.IO) {
        dao.findRecent(rechargeNumber, amount, since)
    }

    override suspend fun findRecentForNumber(rechargeNumber: String, since: Long): ExternalRechargeEntity? =
        withContext(Dispatchers.IO) { dao.findRecentForNumber(rechargeNumber, since) }

    override suspend fun findLatestByNumberAndAmount(rechargeNumber: String, amount: Double): ExternalRechargeEntity? =
        withContext(Dispatchers.IO) { dao.findLatestByNumberAndAmount(rechargeNumber, amount) }
}
