package com.amtel.autorecharge.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.amtel.autorecharge.data.local.AppDatabase
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity
import com.amtel.autorecharge.domain.model.PlanType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CustomerRepositorySyncTest {
    private lateinit var database: AppDatabase
    private lateinit var repository: CustomerRepositoryImpl

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repository = CustomerRepositoryImpl(
            database,
            database.customerDao(),
            database.customerSyncOutboxDao()
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun customerMutationAndOutboxEventCommitTogether() = runBlocking {
        val id = repository.save(
            CustomerEntity(
                name = "Synthetic Customer",
                payingNumber = "252710000001",
                rechargeNumber = "252710000002",
                plan = PlanType.BULAAL
            )
        )

        val customer = database.customerDao().getById(id)
        val event = database.customerSyncOutboxDao().getReadyForBackup().single()

        assertNotNull(customer)
        assertEquals(customer?.syncId, event.entityId)
        assertEquals("upsert", event.operation)
        assertEquals(customer?.entityVersion, event.entityVersion)
    }

    @Test
    fun updateAndDeleteQueueVersionedUpsertAndTombstone() = runBlocking {
        val id = repository.save(
            CustomerEntity(
                name = "Before",
                payingNumber = "252710000001",
                rechargeNumber = "252710000002",
                plan = PlanType.BULAAL
            )
        )
        val before = checkNotNull(database.customerDao().getById(id))
        repository.update(before.copy(name = "After"))
        val updated = checkNotNull(database.customerDao().getById(id))
        repository.delete(updated)

        val deleted = checkNotNull(database.customerDao().getByIdIncludingDeleted(id))
        val events = database.customerSyncOutboxDao().getReadyForBackup()
        val ordered = events.sortedBy { it.entityVersion }
        assertEquals(3, ordered.size)
        assertEquals(listOf("upsert", "upsert", "delete"), ordered.map { it.operation })
        assertEquals(3, deleted.entityVersion)
        assertNotNull(deleted.deletedAt)
        assertEquals(0, repository.getAll().first().size)
    }

    @Test
    fun outboxBatchesStayAtOrBelow100AndUnacknowledgedEventsRemainRetryable() = runBlocking {
        val outbox = database.customerSyncOutboxDao()
        val events = (1..101).map { version ->
            CustomerSyncOutboxEntity(
                eventId = "event-$version",
                entityId = "entity-$version",
                operation = "upsert",
                entityVersion = version,
                payload = "{}",
                createdAt = version.toLong()
            )
        }
        events.forEach { outbox.insertIfAbsent(it) }

        val firstBatch = outbox.getReady(now = 100, limit = 100)
        assertEquals(100, firstBatch.size)
        outbox.deleteAcknowledged(firstBatch.map { it.eventId })

        val afterPartialSuccess = outbox.getReady(now = 100, limit = 100).single()
        assertEquals(events.last().eventId, afterPartialSuccess.eventId)
        outbox.scheduleRetry(listOf(afterPartialSuccess.eventId), nextAttemptAt = 500)
        assertEquals(0, outbox.getReady(now = 499, limit = 100).size)
        assertEquals(afterPartialSuccess.eventId, outbox.getReady(now = 500, limit = 100).single().eventId)
    }
}
