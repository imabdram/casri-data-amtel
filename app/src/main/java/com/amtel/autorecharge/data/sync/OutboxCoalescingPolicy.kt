package com.amtel.autorecharge.data.sync

import com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity

/**
 * Decides whether a newer outbox snapshot makes an older one redundant.
 *
 * Every history event is a full current-state snapshot, so a newer version for the same
 * entity already contains the older one's state. Quarantined (`BLOCKED`) events are never
 * superseded: they are kept for explicit recovery and inspection.
 */
object OutboxCoalescingPolicy {
    fun canSupersede(
        existingVersion: Int,
        existingStatus: String,
        incomingVersion: Int
    ): Boolean = existingStatus in setOf(
        CustomerSyncOutboxEntity.PENDING,
        CustomerSyncOutboxEntity.RETRY
    ) && existingVersion < incomingVersion
}
