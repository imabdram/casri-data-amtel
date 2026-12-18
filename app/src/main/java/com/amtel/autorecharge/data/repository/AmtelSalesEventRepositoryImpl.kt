package com.amtel.autorecharge.data.repository

import com.amtel.autorecharge.data.local.dao.AmtelSalesEventDao
import com.amtel.autorecharge.data.local.entity.AmtelSalesEventEntity
import com.amtel.autorecharge.domain.repository.AmtelSalesEventRepository
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AmtelSalesEventRepositoryImpl @Inject constructor(
    private val database: com.amtel.autorecharge.data.local.AppDatabase,
    private val dao: AmtelSalesEventDao,
    private val outboxDao: com.amtel.autorecharge.data.local.dao.CustomerSyncOutboxDao
) : AmtelSalesEventRepository {
    override suspend fun record(event: AmtelSalesEventEntity): Long = withContext(Dispatchers.IO) {
        database.withTransaction {
            val now = System.currentTimeMillis()
            val toSave = event.copy(updatedAt = if (event.updatedAt > 0) event.updatedAt else now)
            val id = dao.insert(toSave)
            if (id != -1L) {
                val saved = dao.getByEventRef(toSave.eventRef) ?: toSave.copy(id = id)
                com.amtel.autorecharge.data.sync.SyncEventOutbox.enqueue(
                    outboxDao = outboxDao,
                    entityType = com.amtel.autorecharge.data.repository.CustomerSyncRoomApplier.ENTITY_AMTEL_SALES_EVENT,
                    entityId = saved.syncId,
                    operation = "upsert",
                    entityVersion = saved.syncVersion,
                    payload = com.amtel.autorecharge.data.repository.CustomerSyncRoomApplier.amtelSalesPayload(saved)
                )
            }
            id
        }
    }

    override fun observeTodaySales(startOfDay: Long): Flow<Double> = dao.observeTodaySales(startOfDay)
}
