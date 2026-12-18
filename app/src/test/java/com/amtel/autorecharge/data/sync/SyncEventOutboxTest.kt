package com.amtel.autorecharge.data.sync

import com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class SyncEventOutboxTest {

    @Test
    fun `event ids are unique uuids usable as idempotency keys`() {
        val first = SyncEventOutbox.newEvent("transaction", "e-1", "upsert", 1, "{}")
        val second = SyncEventOutbox.newEvent("transaction", "e-1", "upsert", 1, "{}")

        assertEquals(first.eventId, UUID.fromString(first.eventId).toString())
        assertNotEquals(first.eventId, second.eventId)
    }

    @Test
    fun `events keep the entity identity, type, and version`() {
        val event = SyncEventOutbox.newEvent(
            entityType = CustomerSyncOutboxEntity.ENTITY_UNKNOWN_PAYMENT,
            entityId = "entity-uuid",
            operation = "upsert",
            entityVersion = 4,
            payload = "{\"schemaVersion\":1}",
            createdAt = 1_234
        )

        assertEquals(CustomerSyncOutboxEntity.ENTITY_UNKNOWN_PAYMENT, event.entityType)
        assertEquals("entity-uuid", event.entityId)
        assertEquals("upsert", event.operation)
        assertEquals(4, event.entityVersion)
        assertEquals("{\"schemaVersion\":1}", event.payload)
        assertEquals(1_234, event.createdAt)
        assertEquals(CustomerSyncOutboxEntity.PENDING, event.status)
    }

    @Test
    fun `every supported entity type can be represented`() {
        val types = listOf(
            CustomerSyncOutboxEntity.ENTITY_CUSTOMER,
            CustomerSyncOutboxEntity.ENTITY_TRANSACTION,
            CustomerSyncOutboxEntity.ENTITY_UNKNOWN_PAYMENT,
            CustomerSyncOutboxEntity.ENTITY_EXTERNAL_RECHARGE,
            CustomerSyncOutboxEntity.ENTITY_IGNORED_NUMBER
        )
        types.forEach { type ->
            val event = SyncEventOutbox.newEvent(type, UUID.randomUUID().toString(), "upsert", 1, null)
            assertEquals(type, event.entityType)
            assertTrue(event.eventId.isNotBlank())
        }
    }
}
