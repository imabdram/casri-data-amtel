package com.amtel.autorecharge.data.sync

import com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OutboxCoalescingPolicyTest {

    @Test
    fun `older pending or retrying snapshot is superseded`() {
        assertTrue(
            OutboxCoalescingPolicy.canSupersede(
                existingVersion = 2,
                existingStatus = CustomerSyncOutboxEntity.PENDING,
                incomingVersion = 3
            )
        )
        assertTrue(
            OutboxCoalescingPolicy.canSupersede(
                existingVersion = 2,
                existingStatus = CustomerSyncOutboxEntity.RETRY,
                incomingVersion = 3
            )
        )
    }

    @Test
    fun `blocked events are never superseded`() {
        assertFalse(
            OutboxCoalescingPolicy.canSupersede(
                existingVersion = 2,
                existingStatus = CustomerSyncOutboxEntity.BLOCKED,
                incomingVersion = 3
            )
        )
    }

    @Test
    fun `equal or newer existing versions are kept`() {
        assertFalse(
            OutboxCoalescingPolicy.canSupersede(
                existingVersion = 3,
                existingStatus = CustomerSyncOutboxEntity.PENDING,
                incomingVersion = 3
            )
        )
        assertFalse(
            OutboxCoalescingPolicy.canSupersede(
                existingVersion = 4,
                existingStatus = CustomerSyncOutboxEntity.PENDING,
                incomingVersion = 3
            )
        )
    }
}
