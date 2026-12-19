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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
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
            entityType = "customer",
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

    @Test
    fun duplicateNumberFromAnotherDeviceIsKeptButPaused() = runBlocking {
        database.customerDao().insert(customer())
        val remoteId = UUID.randomUUID().toString()

        applier.applyResponse(emptyList(), listOf(event(remoteId, version = 1)), cursor = 2)

        val remote = checkNotNull(database.customerDao().getBySyncId(remoteId))
        assertEquals(false, remote.isEnabled)
        assertEquals(2, database.customerDao().getAllIncludingDeleted().size)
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
        entityType = "customer",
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
        updatedAt: Long = 1,
        deviceId: String? = null
    ) = PulledCustomerEvent(
        sequence = version.toLong(),
        eventId = UUID.randomUUID().toString(),
        entityId = entityId,
        entityType = "customer",
        operation = "upsert",
        entityVersion = version,
        updatedAt = updatedAt,
        deviceId = deviceId,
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

    @Test
    fun remoteTransactionAppliesOnceWithoutCreatingAnotherOutboxEvent() = runBlocking {
        val entityId = UUID.randomUUID().toString()
        val remote = historyEvent(
            entityType = "transaction",
            entityId = entityId,
            version = 1,
            sequence = 1,
            updatedAt = 10,
            payload = JSONObject()
                .put("uniqueKey", "SAHAL-REMOTE-1")
                .put("provider", "SAHAL")
                .put("customerName", "Amina")
                .put("payingNumber", "252710000001")
                .put("rechargeNumber", "252710000002")
                .put("amount", 2.5)
                .put("plan", "BULAAL")
                .put("status", "CONFIRMED")
                .put("timestamp", 10)
                .put("receivedAt", 10)
                .put("fingerprint", "fp-remote-1")
                .put("updatedAt", 10)
        )

        applier.applyResponse(emptyList(), listOf(remote), cursor = 1)
        applier.applyResponse(emptyList(), listOf(remote), cursor = 1)

        assertEquals("CONFIRMED", database.transactionDao().getBySyncId(entityId)?.status?.name)
        assertEquals(1, database.transactionDao().getAll().first().size)
        assertEquals(0, database.customerSyncOutboxDao().count())
    }

    @Test
    fun remoteTransactionWithKnownFingerprintDoesNotCreateADuplicate() = runBlocking {
        val localId = database.transactionDao().insert(
            com.amtel.autorecharge.data.local.entity.TransactionEntity(
                uniqueKey = "LOCAL-1",
                provider = "SAHAL",
                customerName = "Amina",
                payingNumber = "252710000001",
                rechargeNumber = "252710000002",
                amount = 2.5,
                plan = PlanType.BULAAL,
                ussdCode = "PIN",
                status = com.amtel.autorecharge.domain.model.TransactionStatus.QUEUED,
                rawSms = "",
                timestamp = 5,
                receivedAt = 5,
                fingerprint = "fp-shared"
            )
        )
        assertTrue(localId > 0)

        applier.applyResponse(
            emptyList(),
            listOf(
                historyEvent(
                    entityType = "transaction",
                    entityId = UUID.randomUUID().toString(),
                    version = 1,
                    sequence = 2,
                    updatedAt = 20,
                    payload = JSONObject()
                        .put("uniqueKey", "REMOTE-2")
                        .put("provider", "SAHAL")
                        .put("amount", 2.5)
                        .put("plan", "BULAAL")
                        .put("status", "QUEUED")
                        .put("timestamp", 20)
                        .put("fingerprint", "fp-shared")
                        .put("updatedAt", 20)
                )
            ),
            cursor = 2
        )

        assertEquals(1, database.transactionDao().getAll().first().size)
    }

    @Test
    fun remoteUnknownPaymentDismissalUpdatesTheReadModel() = runBlocking {
        val entityId = UUID.randomUUID().toString()
        applier.applyResponse(
            emptyList(),
            listOf(
                historyEvent(
                    "unknown_payment", entityId, version = 1, sequence = 1, updatedAt = 10,
                    payload = JSONObject()
                        .put("uniqueKey", "U-1").put("provider", "MYCASH").put("amount", 1.0)
                        .put("isDismissed", false).put("timestamp", 10).put("fingerprint", "fp-u-1")
                        .put("updatedAt", 10)
                )
            ),
            cursor = 1
        )
        applier.applyResponse(
            emptyList(),
            listOf(
                historyEvent(
                    "unknown_payment", entityId, version = 2, sequence = 2, updatedAt = 20,
                    payload = JSONObject()
                        .put("uniqueKey", "U-1").put("provider", "MYCASH").put("amount", 1.0)
                        .put("isDismissed", true).put("timestamp", 10).put("fingerprint", "fp-u-1")
                        .put("updatedAt", 20)
                )
            ),
            cursor = 2
        )

        assertEquals(true, database.unknownPaymentDao().getBySyncId(entityId)?.isDismissed)
        assertEquals(0, database.customerSyncOutboxDao().count())
    }

    @Test
    fun remoteIgnoredNumberAddThenRemove() = runBlocking {
        val entityId = UUID.randomUUID().toString()
        applier.applyResponse(
            emptyList(),
            listOf(
                historyEvent(
                    "ignored_number", entityId, version = 1, sequence = 1, updatedAt = 10,
                    payload = JSONObject()
                        .put("normalizedNumber", "710000009").put("senderName", "Spam")
                        .put("ignoredAt", 10).put("updatedAt", 10).put("deleted", false)
                )
            ),
            cursor = 1
        )
        assertNotNull(database.ignoredNumberDao().getByNumber("710000009"))

        applier.applyResponse(
            emptyList(),
            listOf(
                historyEvent(
                    "ignored_number", entityId, version = 2, sequence = 2, updatedAt = 20,
                    payload = JSONObject()
                        .put("normalizedNumber", "710000009").put("senderName", "Spam")
                        .put("ignoredAt", 10).put("updatedAt", 20).put("deleted", true)
                )
            ),
            cursor = 2
        )
        assertEquals(null, database.ignoredNumberDao().getByNumber("710000009"))
    }

    @Test
    fun acknowledgedEchoDoesNotClearDeviceLocalTransactionFields() = runBlocking {
        val local = com.amtel.autorecharge.data.local.entity.TransactionEntity(
            uniqueKey = "SAHAL-ECHO-1",
            provider = "SAHAL",
            customerId = 42,
            customerName = "Amina",
            payingNumber = "252710000001",
            rechargeNumber = "252710000002",
            amount = 2.5,
            plan = PlanType.BULAAL,
            ussdCode = "*918*252710000002*2*5*PIN#",
            status = com.amtel.autorecharge.domain.model.TransactionStatus.QUEUED,
            rawSms = "private local sms",
            timestamp = 5,
            receivedAt = 5,
            fingerprint = "fp-echo",
            updatedAt = 5
        )
        val localId = database.transactionDao().insert(local)
        val saved = checkNotNull(database.transactionDao().getById(localId))
        val eventId = UUID.randomUUID().toString()
        database.customerSyncOutboxDao().insertIfAbsent(
            CustomerSyncOutboxEntity(
                eventId = eventId,
                entityId = saved.syncId,
                entityType = "transaction",
                operation = "upsert",
                entityVersion = saved.syncVersion,
                payload = "{}",
                createdAt = 1
            )
        )

        applier.applyResponse(
            acknowledgedEventIds = listOf(eventId),
            events = listOf(
                historyEvent(
                    entityType = "transaction",
                    entityId = saved.syncId,
                    eventId = eventId,
                    version = saved.syncVersion,
                    sequence = 1,
                    updatedAt = saved.updatedAt,
                    payload = JSONObject()
                        .put("uniqueKey", saved.uniqueKey)
                        .put("provider", saved.provider)
                        .put("amount", saved.amount)
                        .put("plan", saved.plan.name)
                        .put("status", saved.status.name)
                        .put("timestamp", saved.timestamp)
                        .put("fingerprint", saved.fingerprint)
                        .put("updatedAt", saved.updatedAt)
                )
            ),
            cursor = 1
        )

        val current = checkNotNull(database.transactionDao().getBySyncId(saved.syncId))
        assertEquals(42L, current.customerId ?: -1L)
        assertEquals(saved.ussdCode, current.ussdCode)
        assertEquals("private local sms", current.rawSms)
        assertEquals(0, database.customerSyncOutboxDao().count())
    }

    @Test
    fun remoteUnknownPaymentTombstoneHidesItWithoutHardDelete() = runBlocking {
        val entityId = UUID.randomUUID().toString()
        applier.applyResponse(
            emptyList(),
            listOf(
                historyEvent(
                    "unknown_payment", entityId, version = 1, sequence = 1, updatedAt = 10,
                    payload = JSONObject()
                        .put("uniqueKey", "U-TOMBSTONE").put("provider", "MYCASH").put("amount", 1.0)
                        .put("isDismissed", false).put("timestamp", 10).put("fingerprint", "fp-u-2")
                        .put("updatedAt", 10).put("deleted", false)
                )
            ),
            cursor = 1
        )
        applier.applyResponse(
            emptyList(),
            listOf(
                historyEvent(
                    "unknown_payment", entityId, version = 2, sequence = 2, updatedAt = 20,
                    payload = JSONObject()
                        .put("uniqueKey", "U-TOMBSTONE").put("provider", "MYCASH").put("amount", 1.0)
                        .put("isDismissed", true).put("timestamp", 10).put("fingerprint", "fp-u-2")
                        .put("updatedAt", 20).put("deleted", true)
                )
            ),
            cursor = 2
        )

        val current = checkNotNull(database.unknownPaymentDao().getBySyncId(entityId))
        assertEquals(20L, current.deletedAt ?: -1L)
        assertEquals(true, current.isDismissed)
        assertEquals(0, database.unknownPaymentDao().getActive().first().size)
    }

    @Test
    fun ownDeviceEventIsSkippedEvenAfterItsOutboxRowIsGone() = runBlocking {
        val entityId = UUID.randomUUID().toString()

        applier.applyResponse(
            acknowledgedEventIds = emptyList(),
            events = listOf(event(entityId, version = 1, deviceId = "synthetic-device")),
            cursor = 1,
            localDeviceId = "synthetic-device"
        )

        assertEquals(null, database.customerDao().getBySyncId(entityId))
        assertEquals(1, database.customerSyncStateDao().get()?.cursor)
    }

    @Test
    fun remoteQueuedTransactionIsHistoryAndNotLocalUssdWork() = runBlocking {
        val entityId = UUID.randomUUID().toString()

        applier.applyResponse(
            acknowledgedEventIds = emptyList(),
            events = listOf(
                historyEvent(
                    entityType = "transaction",
                    entityId = entityId,
                    version = 1,
                    sequence = 1,
                    updatedAt = 10,
                    deviceId = "other-device",
                    payload = JSONObject()
                        .put("uniqueKey", "SAHAL-REMOTE-QUEUED")
                        .put("provider", "SAHAL")
                        .put("amount", 2.5)
                        .put("plan", "BULAAL")
                        .put("status", "QUEUED")
                        .put("timestamp", 10)
                        .put("fingerprint", "fp-remote-queued")
                        .put("updatedAt", 10)
                )
            ),
            cursor = 1,
            localDeviceId = "synthetic-device"
        )

        val saved = checkNotNull(database.transactionDao().getBySyncId(entityId))
        assertEquals("QUEUED", saved.status.name)
        assertEquals(true, saved.remoteApplied)
        assertEquals(0, database.transactionDao().getQueued().size)
    }

    private fun historyEvent(
        entityType: String,
        entityId: String,
        version: Int,
        sequence: Long,
        updatedAt: Long,
        payload: JSONObject,
        eventId: String = UUID.randomUUID().toString(),
        deviceId: String? = null
    ) = PulledCustomerEvent(
        sequence = sequence,
        eventId = eventId,
        entityId = entityId,
        entityType = entityType,
        operation = "upsert",
        entityVersion = version,
        updatedAt = updatedAt,
        payload = payload,
        deviceId = deviceId
    )
}
