package com.amtel.autorecharge.domain.usecase

import com.amtel.autorecharge.domain.model.TransactionStatus
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RemoteRechargePolicyTest {

    @Test
    fun `failed review and invalid amount transactions can be retried remotely`() {
        assertNull(RemoteRechargePolicy.rejectionReason(TransactionStatus.FAILED, 10.0))
        assertNull(RemoteRechargePolicy.rejectionReason(TransactionStatus.MANUAL_REVIEW, 10.0))
        assertNull(RemoteRechargePolicy.rejectionReason(TransactionStatus.INVALID_AMOUNT, 10.0))
    }

    @Test
    fun `transactions already in progress or completed are rejected`() {
        listOf(
            TransactionStatus.QUEUED,
            TransactionStatus.SENDING,
            TransactionStatus.SENT,
            TransactionStatus.CONFIRMED,
            TransactionStatus.DISMISSED
        ).forEach { status ->
            assertNotNull(status.name, RemoteRechargePolicy.rejectionReason(status, 10.0))
        }
    }

    @Test
    fun `non-positive amounts are rejected`() {
        assertNotNull(RemoteRechargePolicy.rejectionReason(TransactionStatus.FAILED, 0.0))
        assertNotNull(RemoteRechargePolicy.rejectionReason(TransactionStatus.FAILED, -1.0))
    }
}
