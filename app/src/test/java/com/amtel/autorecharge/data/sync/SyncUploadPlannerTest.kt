package com.amtel.autorecharge.data.sync

import com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class SyncUploadPlannerTest {

    private fun event(id: String) = CustomerSyncOutboxEntity(
        eventId = id,
        entityId = "entity-$id",
        entityType = CustomerSyncOutboxEntity.ENTITY_TRANSACTION,
        operation = "upsert",
        entityVersion = 1,
        payload = "{}",
        createdAt = id.hashCode().toLong()
    )

    /**
     * Drives the planner like the repository does against a server that rejects any batch
     * containing [invalidId]. Later valid events must still be uploaded.
     */
    private fun runPlanner(
        events: List<CustomerSyncOutboxEntity>,
        invalidId: String
    ): Pair<List<String>, List<String>> {
        val planner = SyncUploadPlanner(events)
        val uploaded = mutableListOf<String>()
        val blocked = mutableListOf<String>()
        var guard = 0
        while (true) {
            val segment = planner.nextSegment() ?: break
            check(guard++ < 100) { "Planner did not terminate." }
            if (segment.any { it.eventId == invalidId }) {
                planner.onRejected()?.let { blocked += it.eventId }
            } else {
                uploaded += segment.map { it.eventId }
                planner.onUploaded()
            }
        }
        return uploaded to blocked
    }

    @Test
    fun `invalid event is quarantined and later valid events still upload`() {
        val (uploaded, blocked) = runPlanner(
            listOf(event("good-1"), event("bad"), event("good-2")),
            invalidId = "bad"
        )

        assertEquals(listOf("bad"), blocked)
        assertEquals(listOf("good-1", "good-2"), uploaded)
    }

    @Test
    fun `valid batch uploads as one segment`() {
        val planner = SyncUploadPlanner(listOf(event("a"), event("b"), event("c")))

        assertEquals(listOf("a", "b", "c"), planner.nextSegment()?.map { it.eventId })
        planner.onUploaded()
        assertEquals(null, planner.nextSegment())
    }

    @Test
    fun `rejected singleton is returned for quarantine`() {
        val planner = SyncUploadPlanner(listOf(event("only")))

        assertEquals("only", planner.onRejected()?.eventId)
        assertEquals(null, planner.nextSegment())
    }

    @Test
    fun `every event is quarantined exactly once when the server rejects everything`() {
        val events = (1..7).map { event("e$it") }
        val planner = SyncUploadPlanner(events)
        val blocked = mutableListOf<String>()
        var guard = 0
        while (true) {
            val segment = planner.nextSegment() ?: break
            check(guard++ < 100)
            if (segment.size > 1) {
                assertEquals(null, planner.onRejected())
            } else {
                blocked += requireNotNull(planner.onRejected()).eventId
            }
        }

        assertEquals(events.map { it.eventId }.toSet(), blocked.toSet())
        assertEquals(events.size, blocked.size)
    }
}
