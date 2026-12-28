package com.amtel.autorecharge.data.repository

import com.amtel.autorecharge.data.local.dao.CustomerDao
import com.amtel.autorecharge.data.local.dao.CustomerSyncOutboxDao
import com.amtel.autorecharge.data.local.AppDatabase
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity
import com.amtel.autorecharge.data.local.model.CustomerRechargeSummary
import com.amtel.autorecharge.domain.repository.CustomerRepository
import com.amtel.autorecharge.domain.ussd.PhoneNormalizer
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CustomerRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val customerDao: CustomerDao,
    private val outboxDao: CustomerSyncOutboxDao
) : CustomerRepository {

    override fun getAll(): Flow<List<CustomerEntity>> = customerDao.getAll()

    override suspend fun getAllIncludingDeleted(): List<CustomerEntity> = withContext(Dispatchers.IO) {
        customerDao.getAllIncludingDeleted()
    }

    override suspend fun getById(id: Long): CustomerEntity? = withContext(Dispatchers.IO) {
        customerDao.getById(id)
    }

    override suspend fun findBySyncId(syncId: String): CustomerEntity? = withContext(Dispatchers.IO) {
        customerDao.getBySyncId(syncId)
    }

    override suspend fun findByNumber(number: String): CustomerEntity? = withContext(Dispatchers.IO) {
        // Ambiguous when two customers share the number after a cross-device merge: return null
        // so a payment is held for review instead of being recharged to a guessed Amtel number.
        customerDao.findByNumber(PhoneNormalizer.normalize(number)).singleOrNull()
    }

    override fun search(query: String): Flow<List<CustomerEntity>> = customerDao.search(query)

    override fun observeRechargeSummaries(): Flow<List<CustomerRechargeSummary>> =
        customerDao.observeRechargeSummaries()

    override fun observeCount(): Flow<Int> = customerDao.observeCount()

    override suspend fun findByAnyNumberExcept(number: String, excludeId: Long): CustomerEntity? =
        withContext(Dispatchers.IO) {
            customerDao.findByAnyNumberExcept(PhoneNormalizer.normalize(number), excludeId)
        }

    override suspend fun save(customer: CustomerEntity, queueSync: Boolean): Long = withContext(Dispatchers.IO) {
        val normalized = customer.copy(
            payingNumber = PhoneNormalizer.normalize(customer.payingNumber),
            payingNumber2 = customer.payingNumber2
                ?.takeIf { it.isNotBlank() }
                ?.let { PhoneNormalizer.normalize(it) },
            rechargeNumber = PhoneNormalizer.normalize(customer.rechargeNumber)
        )
        database.withTransaction {
            val current = if (normalized.id == 0L) {
                customerDao.getBySyncId(normalized.syncId)
            } else {
                customerDao.getByIdIncludingDeleted(normalized.id)
            }
            if (current == null) {
                val inserted = normalized.copy(
                    id = 0,
                    entityVersion = normalized.entityVersion.coerceAtLeast(1),
                    updatedAt = normalized.updatedAt.takeIf { it > 0 } ?: System.currentTimeMillis(),
                    deletedAt = normalized.deletedAt
                )
                val id = customerDao.insert(inserted)
                val saved = checkNotNull(customerDao.getByIdIncludingDeleted(id))
                if (queueSync) enqueue(saved, if (saved.deletedAt == null) "upsert" else "delete")
                id
            } else {
                val saved = normalized.copy(
                    id = current.id,
                    syncId = current.syncId,
                    entityVersion = maxOf(current.entityVersion, normalized.entityVersion) + 1,
                    updatedAt = System.currentTimeMillis(),
                    deletedAt = normalized.deletedAt
                )
                customerDao.update(saved)
                if (queueSync) enqueue(saved, if (saved.deletedAt == null) "upsert" else "delete")
                saved.id
            }
        }
    }

    override suspend fun update(customer: CustomerEntity) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val current = checkNotNull(customerDao.getByIdIncludingDeleted(customer.id)) {
                "Customer ${customer.id} no longer exists."
            }
            val saved = customer.copy(
                syncId = current.syncId,
                entityVersion = current.entityVersion + 1,
                updatedAt = System.currentTimeMillis(),
                deletedAt = null,
                payingNumber = PhoneNormalizer.normalize(customer.payingNumber),
                payingNumber2 = customer.payingNumber2
                    ?.takeIf { it.isNotBlank() }
                    ?.let { PhoneNormalizer.normalize(it) },
                rechargeNumber = PhoneNormalizer.normalize(customer.rechargeNumber)
            )
            customerDao.update(saved)
            enqueue(saved, "upsert")
        }
    }

    override suspend fun delete(customer: CustomerEntity) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val current = customerDao.getByIdIncludingDeleted(customer.id) ?: return@withTransaction
            if (current.deletedAt != null) return@withTransaction
            val deletedAt = System.currentTimeMillis()
            val tombstone = current.copy(
                entityVersion = current.entityVersion + 1,
                updatedAt = deletedAt,
                deletedAt = deletedAt
            )
            customerDao.update(tombstone)
            enqueue(tombstone, "delete")
        }
    }

    override suspend fun count(): Int = withContext(Dispatchers.IO) {
        customerDao.count()
    }

    private suspend fun enqueue(customer: CustomerEntity, operation: String) {
        val payload = if (operation == "delete") null else JSONObject()
            .put("name", customer.name)
            .put("payingNumber", customer.payingNumber)
            .put("payingNumber2", customer.payingNumber2 ?: JSONObject.NULL)
            .put("rechargeNumber", customer.rechargeNumber)
            .put("plan", customer.plan.name)
            .put("isEnabled", customer.isEnabled)
            .put("createdAt", customer.createdAt)
            .put("updatedAt", customer.updatedAt)
            .put("debtAmount", customer.debtAmount)
            .toString()
        outboxDao.coalesceAndInsert(
            CustomerSyncOutboxEntity(
                eventId = UUID.randomUUID().toString(),
                entityId = customer.syncId,
                operation = operation,
                entityVersion = customer.entityVersion,
                payload = payload,
                createdAt = System.currentTimeMillis()
            )
        )
    }
}
