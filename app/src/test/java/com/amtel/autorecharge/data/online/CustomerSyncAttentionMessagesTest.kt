package com.amtel.autorecharge.data.online

import org.junit.Assert.assertEquals
import org.junit.Test

class CustomerSyncAttentionMessagesTest {
    @Test
    fun revokedDeviceHasClearNeedsAttentionMessage() {
        assertEquals(
            CustomerSyncAttentionMessages.DEVICE_REVOKED,
            CustomerSyncAttentionMessages.forCode(CustomerSyncAttentionMessages.DEVICE_UNAVAILABLE_CODE)
        )
    }
}
