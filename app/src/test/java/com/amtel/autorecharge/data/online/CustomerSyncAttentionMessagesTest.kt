package com.amtel.autorecharge.data.online

import com.amtel.autorecharge.domain.repository.SyncAttentionKind
import org.junit.Assert.assertEquals
import org.junit.Test

class CustomerSyncAttentionMessagesTest {
    @Test
    fun revokedDeviceHasItsOwnReasonAndMessage() {
        val attention = CustomerSyncAttentionMessages.forCode(
            CustomerSyncAttentionMessages.DEVICE_UNAVAILABLE_CODE,
            409
        )

        assertEquals(SyncAttentionKind.DEVICE, attention.kind)
        assertEquals(CustomerSyncAttentionMessages.DEVICE_REVOKED, attention.message)
    }

    @Test
    fun removedDeviceIsDistinctFromAnUnregisteredOne() {
        val attention = CustomerSyncAttentionMessages.forCode(
            CustomerSyncAttentionMessages.DEVICE_REVOKED_CODE,
            409
        )

        assertEquals(SyncAttentionKind.DEVICE, attention.kind)
        assertEquals(CustomerSyncAttentionMessages.DEVICE_REMOVED, attention.message)
    }

    @Test
    fun expiredSessionIsAuthenticationNotAGenericDeadEnd() {
        val attention = CustomerSyncAttentionMessages.forCode(
            CustomerSyncAttentionMessages.AUTHENTICATION_REQUIRED_CODE,
            401
        )

        assertEquals(SyncAttentionKind.AUTHENTICATION, attention.kind)
        assertEquals(CustomerSyncAttentionMessages.AUTHENTICATION_REQUIRED, attention.message)
    }

    @Test
    fun accountAccessErrorsAreDistinctFromAuthentication() {
        for (code in listOf(
            CustomerSyncAttentionMessages.ACCOUNT_SUSPENDED_CODE,
            CustomerSyncAttentionMessages.ACCOUNT_ACCESS_DENIED_CODE,
            CustomerSyncAttentionMessages.ACCOUNT_INACTIVE_CODE
        )) {
            val attention = CustomerSyncAttentionMessages.forCode(code, 403)
            assertEquals(code, SyncAttentionKind.ACCOUNT_ACCESS, attention.kind)
        }
    }

    @Test
    fun passwordAndRequestProblemsMapToActionableKinds() {
        assertEquals(
            SyncAttentionKind.PASSWORD_CHANGE,
            CustomerSyncAttentionMessages.forCode(
                CustomerSyncAttentionMessages.PASSWORD_CHANGE_REQUIRED_CODE,
                403
            ).kind
        )
        assertEquals(
            SyncAttentionKind.INVALID_REQUEST,
            CustomerSyncAttentionMessages.forCode(
                CustomerSyncAttentionMessages.INVALID_REQUEST_CODE,
                400
            ).kind
        )
    }

    @Test
    fun olderServerWithoutCodesFallsBackToHttpStatus() {
        assertEquals(SyncAttentionKind.DEVICE, CustomerSyncAttentionMessages.forCode(null, 409).kind)
        assertEquals(SyncAttentionKind.ACCOUNT_ACCESS, CustomerSyncAttentionMessages.forCode(null, 403).kind)
        assertEquals(SyncAttentionKind.AUTHENTICATION, CustomerSyncAttentionMessages.forCode(null, 401).kind)
        // An unknown failure still names authentication instead of a permanent generic state.
        assertEquals(SyncAttentionKind.AUTHENTICATION, CustomerSyncAttentionMessages.forCode(null, null).kind)
    }
}
