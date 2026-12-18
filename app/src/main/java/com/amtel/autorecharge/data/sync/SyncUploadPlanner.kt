package com.amtel.autorecharge.data.sync

import com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity

/**
 * Isolates an event that the server permanently rejects without dropping the rest of the batch.
 *
 * The server validates a whole upload batch and rejects it with HTTP 400 when any event is
 * invalid. Retrying the same batch forever would wedge every later event. This planner keeps the
 * rejected batch as segments: a rejected multi-event segment is split in half and retried, and a
 * rejected single event is returned so the caller can quarantine it. Valid segments are uploaded
 * normally. Events are never discarded here.
 */
internal class SyncUploadPlanner(events: List<CustomerSyncOutboxEntity>) {
    private val segments = ArrayDeque<List<CustomerSyncOutboxEntity>>()

    init {
        if (events.isNotEmpty()) segments.addLast(events)
    }

    fun nextSegment(): List<CustomerSyncOutboxEntity>? = segments.firstOrNull()

    fun onUploaded() {
        if (segments.isNotEmpty()) segments.removeFirst()
    }

    /** Returns the single event to quarantine when the rejected segment cannot be split further. */
    fun onRejected(): CustomerSyncOutboxEntity? {
        if (segments.isEmpty()) return null
        val segment = segments.removeFirst()
        if (segment.size == 1) return segment.single()
        val middle = segment.size / 2
        // Retry the first half first, then the second half, preserving outbox order.
        segments.addFirst(segment.subList(middle, segment.size))
        segments.addFirst(segment.subList(0, middle))
        return null
    }
}
