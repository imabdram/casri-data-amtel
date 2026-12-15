package com.amtel.autorecharge.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.amtel.autorecharge.data.local.AppDatabase
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity
import com.amtel.autorecharge.data.local.entity.CustomerSyncStateEntity
import com.amtel.autorecharge.data.online.PulledCustomerEvent
import com.amtel.autorecharge.domain.model.PlanType
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class CustomerSyncRoomApplierTest {
    private lateinit var database: AppDatabase
    private lateinit var applier: CustomerSyncRoomApplier

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        applier = CustomerSyncRoomApplier(database)
        runBlocking {
            database.customerSyncStateDao().save(
                CustomerSyncStateEntity(accountId = "synthetic-account", deviceId = "synthetic-device")
            )
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun appliesPulledCustomerAndAdvancesCursor() = runBlocking {
        val entityId = UUID.randomUUID().toString()
        applier.applyResponse(
            acknowledgedEventIds = emptyList(),
            events = listOf(event(entityId, version = 1)),
            cursor = 12,
            syncedAt = 1234
        )

        assertEquals(12, database.customerSyncStateDao().get()?.cursor)
        assertEquals("Remote name", database.customerDao().getBySyncId(entityId)?.name)
        assertEquals(0, database.customerSyncOutboxDao().count())
    }

    @Test
    fun failedRoomApplyDoesNotAcknowledgeOutboxOrAdvanceCursor() = runBlocking {
        val local = customer().copy(updatedAt = 1)
        database.customerDao().insert(local)
        database.customerSyncOutboxDao().insertIfAbsent(outbox(local.syncId, version = 1))

        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                applier.applyResponse(
                    acknowledgedEventIds = listOf("pending-event"),
                    events = listOf(event(local.syncId, version = 2, plan = "NOT_A_PLAN", updatedAt = 2)),
                    cursor = 9
                )
            }
        }

        assertEquals(0, database.customerSyncStateDao().get()?.cursor)
        assertEquals(1, database.customerSyncOutboxDao().count())
    }

    @Test
    fun staleRemoteVersionCannotOverwriteNewerLocalCustomer() = runBlocking {
        val local = customer().copy(name = "New local value", entityVersion = 3)
        database.customerDao().insert(local)

        applier.applyResponse(emptyList(), listOf(event(local.syncId, version = 2)), cursor = 2)

        assertEquals("New local value", database.customerDao().getBySyncId(local.syncId)?.name)
        assertEquals(3, database.customerDao().getBySyncId(local.syncId)?.entityVersion)
    }

    @Test
    fun remoteDeleteCreatesLocalTombstone() = runBlocking {
        val local = customer()
        database.customerDao().insert(local)
        val deletion = PulledCustomerEvent(
            sequence = 3,
            eventId = UUID.randomUUID().toString(),
            entityId = local.syncId,
            operation = "delete",
            entityVersion = 2,
            updatedAt = local.updatedAt + 1,
            payload = null
        )

        applier.applyResponse(emptyList(), listOf(deletion), cursor = 3)

        assertEquals(0, database.customerDao().count())
        val tombstone = database.customerDao().getBySyncId(local.syncId)
        assertNotNull(tombstone)
        assertNotNull(tombstone?.deletedAt)
    }

    @Test
    fun newerRemoteVersionRebasesPendingLocalEditInsteadOfDroppingIt() = runBlocking {
        val local = customer().copy(name = "Offline edit", entityVersion = 2)
        database.customerDao().insert(local)
        database.customerSyncOutboxDao().insertIfAbsent(outbox(local.syncId, version = 2))

        applier.applyResponse(emptyList(), listOf(event(local.syncId, version = 3, name = "Other phone")), cursor = 3)

        val current = checkNotNull(database.customerDao().getBySyncId(local.syncId))
        assertEquals("Offline edit", current.name)
        assertEquals(4, current.entityVersion)
        assertEquals(1, database.customerSyncOutboxDao().count())
    }

    @Test
    fun newerEditWinsEvenWhenItsEntityVersionIsLower() = runBlocking {
        val local = customer().copy(name = "Older local edit", updatedAt = 100, entityVersion = 5)
        database.customerDao().insert(local)
        database.customerSyncOutboxDao().insertIfAbsent(outbox(local.syncId, version = 5))

        applier.applyResponse(
            emptyList(),
            listOf(event(local.syncId, version = 2, name = "Latest remote edit", updatedAt = 200)),
            cursor = 6
        )

        val current = checkNotNull(database.customerDao().getBySyncId(local.syncId))
        assertEquals("Latest remote edit", current.name)
        assertEquals(200L, current.updatedAt)
        assertEquals(0, database.customerSyncOutboxDao().count())
    }

    private fun customer() = CustomerEntity(
        name = "Local name",
        payingNumber = "252710000001",
        rechargeNumber = "252710000002",
        plan = PlanType.BULAAL
    )

    private fun outbox(entityId: String, version: Int) = CustomerSyncOutboxEntity(
        eventId = "pending-event",
        entityId = entityId,
        operation = "upsert",
        entityVersion = version,
        payload = "{}",
        createdAt = 1
    )

    private fun event(
        entityId: String,
        version: Int,
        plan: String = PlanType.BULAAL.name,
        name: String = "Remote name",
        updatedAt: Long = 1
    ) = PulledCustomerEvent(
        sequence = version.toLong(),
        eventId = UUID.randomUUID().toString(),
        entityId = entityId,
        operation = "upsert",
        entityVersion = version,
        updatedAt = updatedAt,
        payload = JSONObject()
            .put("name", name)
            .put("payingNumber", "252710000001")
            .put("payingNumber2", JSONObject.NULL)
            .put("rechargeNumber", "252710000002")
            .put("plan", plan)
            .put("isEnabled", true)
            .put("createdAt", 1)
            .put("updatedAt", updatedAt)
    )
}
