package com.amtel.autorecharge.data.sync

import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.TransactionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SyncRemoteMergeTest {

    private fun transaction(
        status: TransactionStatus = TransactionStatus.QUEUED,
        customerId: Long? = 42,
        ussdCode: String = "*918*717654321*2*5*PIN#",
        rawSms: String = "private local sms",
        updatedAt: Long = 100
    ) = TransactionEntity(
        id = 7,
        uniqueKey = "SAHAL-1",
        provider = "SAHAL",
        customerId = customerId,
        customerName = "Amina",
        payingNumber = "0712345678",
        rechargeNumber = "717654321",
        amount = 2.5,
        plan = PlanType.BULAAL,
        ussdCode = ussdCode,
        status = status,
        rawSms = rawSms,
        timestamp = 1_000,
        receivedAt = 1_100,
        fingerprint = "fp-1",
        updatedAt = updatedAt
    )

    private fun unknownPayment(
        isDismissed: Boolean = false,
        deletedAt: Long? = null,
        rawSms: String = "private local sms",
        updatedAt: Long = 100
    ) = UnknownPaymentEntity(
        id = 9,
        uniqueKey = "MYCASH-1",
        provider = "MYCASH",
        senderName = "Sender",
        payingNumber = "0711111111",
        amount = 1.0,
        rawSms = rawSms,
        isDismissed = isDismissed,
        timestamp = 1_000,
        receivedAt = 1_100,
        fingerprint = "fp-2",
        updatedAt = updatedAt,
        deletedAt = deletedAt
    )

    @Test
    fun `remote transaction update keeps device-local fields`() {
        val local = transaction()
        val remote = transaction(
            status = TransactionStatus.CONFIRMED,
            customerId = null,
            ussdCode = "PIN",
            rawSms = "",
            updatedAt = 200
        ).copy(syncVersion = 3, amtelConfirmationRef = "REF-3")

        val merged = SyncRemoteMerge.transaction(local, remote)

        assertEquals(7L, merged.id)
        assertEquals(42L, merged.customerId)
        assertEquals(local.ussdCode, merged.ussdCode)
        assertEquals("private local sms", merged.rawSms)
        assertEquals(TransactionStatus.CONFIRMED, merged.status)
        assertEquals(3, merged.syncVersion)
        assertEquals("REF-3", merged.amtelConfirmationRef)
        assertEquals(200L, merged.updatedAt)
    }

    @Test
    fun `new remote transaction keeps sanitized defaults`() {
        val remote = transaction(
            customerId = null,
            ussdCode = "PIN",
            rawSms = ""
        ).copy(id = 0)

        val merged = SyncRemoteMerge.transaction(null, remote)

        assertEquals(0L, merged.id)
        assertNull(merged.customerId)
        assertEquals("PIN", merged.ussdCode)
        assertEquals("", merged.rawSms)
    }

    @Test
    fun `remote unknown-payment update keeps local raw sms and applies tombstone`() {
        val local = unknownPayment()
        val remote = unknownPayment(
            isDismissed = true,
            deletedAt = 250,
            rawSms = "",
            updatedAt = 250
        ).copy(syncVersion = 4)

        val merged = SyncRemoteMerge.unknownPayment(local, remote)

        assertEquals(9L, merged.id)
        assertEquals("private local sms", merged.rawSms)
        assertEquals(true, merged.isDismissed)
        assertEquals(250L, merged.deletedAt)
        assertEquals(4, merged.syncVersion)
    }

    @Test
    fun `remote-applied marker survives later merges in both directions`() {
        val locallyQueued = transaction().copy(remoteApplied = false)
        val fromOtherPhone = transaction(updatedAt = 200).copy(remoteApplied = true)

        assertEquals(true, SyncRemoteMerge.transaction(locallyQueued, fromOtherPhone).remoteApplied)
        // A later legacy event without an origin must not make the row queueable again.
        assertEquals(
            true,
            SyncRemoteMerge.transaction(fromOtherPhone, transaction(updatedAt = 300)).remoteApplied
        )
        assertEquals(
            false,
            SyncRemoteMerge.transaction(locallyQueued, transaction(updatedAt = 400)).remoteApplied
        )
    }

    @Test
    fun `new remote unknown payment keeps sanitized defaults`() {
        val merged = SyncRemoteMerge.unknownPayment(
            null,
            unknownPayment(rawSms = "").copy(id = 0)
        )

        assertEquals(0L, merged.id)
        assertEquals("", merged.rawSms)
    }
}
