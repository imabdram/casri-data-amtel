package com.amtel.autorecharge.data.sync

import com.amtel.autorecharge.data.local.entity.AmtelSalesEventEntity
import com.amtel.autorecharge.data.local.entity.ExternalRechargeEntity
import com.amtel.autorecharge.data.local.entity.IgnoredNumberEntity
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.TransactionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncPayloadSanitizerTest {

    /** Mirrors `sharedPayloadFields` in the admin-web mobile sync contract. */
    private val serverAllowlist = setOf(
        "schemaVersion", "eventType", "provider", "amount", "status", "plan", "customerRef",
        "providerEventAt", "observedAt", "recordedAt", "senderName", "isDismissed", "rechargeNumber",
        "confirmationRef", "newEvcBalance", "normalizedNumber", "ignoredAt",
        "uniqueKey", "customerName", "payingNumber", "timestamp", "providerEventTimestamp", "receivedAt",
        "fingerprint", "sentAt", "errorMessage", "amtelConfirmationRef", "updatedAt", "deleted",
        "eventRef", "reversedRef", "isReversal"
    )

    private fun transaction(
        status: TransactionStatus = TransactionStatus.QUEUED
    ) = TransactionEntity(
        uniqueKey = "SAHAL-1",
        provider = "SAHAL",
        customerId = 42,
        customerName = "Amina",
        payingNumber = "0712345678",
        rechargeNumber = "717654321",
        amount = 2.5,
        plan = PlanType.BULAAL,
        ussdCode = "*918*717654321*2*5*PIN#",
        status = status,
        rawSms = "raw secret sms body",
        timestamp = 1_000,
        receivedAt = 1_100,
        fingerprint = "fp-1",
        sentAt = 1_200,
        updatedAt = 1_300
    )

    @Test
    fun `transaction payload never contains raw sms, ussd code, pin, or local ids`() {
        val payload = SyncPayloadSanitizer.transaction(transaction())
        assertFalse(payload.containsKey("rawSms"))
        assertFalse(payload.containsKey("ussdCode"))
        assertFalse(payload.containsKey("customerId"))
        assertFalse(payload.containsKey("id"))
        assertFalse(payload.containsKey("syncId"))
        assertFalse(payload.values.any { it.toString().contains("secret") })
        assertFalse(payload.values.any { it.toString().contains("PIN") })
    }

    @Test
    fun `transaction status progression is reflected in the payload`() {
        TransactionStatus.entries.forEach { status ->
            assertEquals(status.name, SyncPayloadSanitizer.transaction(transaction(status))["status"])
        }
    }

    @Test
    fun `unknown payment payload excludes the raw sms body`() {
        val payload = SyncPayloadSanitizer.unknownPayment(
            UnknownPaymentEntity(
                uniqueKey = "MYCASH-1",
                provider = "MYCASH",
                senderName = "Sender",
                payingNumber = "0711111111",
                amount = 1.0,
                rawSms = "raw secret sms body",
                isDismissed = true,
                timestamp = 1_000,
                fingerprint = "fp-2",
                updatedAt = 1_100
            )
        )
        assertFalse(payload.containsKey("rawSms"))
        assertEquals(true, payload["isDismissed"])
        assertEquals(false, payload["deleted"])
    }

    @Test
    fun `ignored number payload carries the stable number and tombstone flag`() {
        val added = SyncPayloadSanitizer.ignoredNumber(
            IgnoredNumberEntity(normalizedNumber = "711111111", senderName = "Spam", ignoredAt = 10, updatedAt = 10)
        )
        assertEquals("711111111", added["normalizedNumber"])
        assertEquals(false, added["deleted"])

        val removed = SyncPayloadSanitizer.ignoredNumber(
            IgnoredNumberEntity(
                normalizedNumber = "711111111",
                senderName = "Spam",
                ignoredAt = 10,
                updatedAt = 20,
                deletedAt = 20
            )
        )
        assertEquals(true, removed["deleted"])
    }

    @Test
    fun `external recharge payload keeps reconciliation fields only`() {
        val payload = SyncPayloadSanitizer.externalRecharge(
            ExternalRechargeEntity(
                confirmationRef = "REF-1",
                rechargeNumber = "717654321",
                amount = 3.0,
                newEvcBalance = 7.5,
                timestamp = 1_000,
                receivedAt = 1_100,
                updatedAt = 1_100
            )
        )
        assertEquals("REF-1", payload["confirmationRef"])
        assertEquals(3.0, payload["amount"])
        assertEquals(7.5, payload["newEvcBalance"])
    }

    @Test
    fun `amtel sale and reversal payloads are distinguished`() {
        val sale = SyncPayloadSanitizer.amtelSalesEvent(
            AmtelSalesEventEntity(
                eventRef = "SALE-1",
                rechargeNumber = "717654321",
                amount = 2.0,
                timestamp = 1_000,
                updatedAt = 1_000
            )
        )
        val reversal = SyncPayloadSanitizer.amtelSalesEvent(
            AmtelSalesEventEntity(
                eventRef = "REV-1",
                reversedRef = "SALE-1",
                amount = 2.0,
                isReversal = true,
                timestamp = 1_100,
                updatedAt = 1_100
            )
        )
        assertEquals(false, sale["isReversal"])
        assertEquals(true, reversal["isReversal"])
        assertEquals("SALE-1", reversal["reversedRef"])
    }

    @Test
    fun `every payload key is on the server allowlist`() {
        val payloads = listOf(
            SyncPayloadSanitizer.transaction(transaction()),
            SyncPayloadSanitizer.unknownPayment(
                UnknownPaymentEntity(
                    uniqueKey = "u", provider = "EVC", senderName = "s", payingNumber = "1",
                    amount = 1.0, rawSms = "", timestamp = 1, receivedAt = 1, fingerprint = "f", updatedAt = 1
                )
            ),
            SyncPayloadSanitizer.ignoredNumber(
                IgnoredNumberEntity(normalizedNumber = "1", senderName = "s", ignoredAt = 1, updatedAt = 1)
            ),
            SyncPayloadSanitizer.externalRecharge(
                ExternalRechargeEntity(
                    confirmationRef = "r", rechargeNumber = "1", amount = 1.0, newEvcBalance = 1.0,
                    timestamp = 1, receivedAt = 1, updatedAt = 1
                )
            ),
            SyncPayloadSanitizer.amtelSalesEvent(
                AmtelSalesEventEntity(eventRef = "e", amount = 1.0, timestamp = 1, updatedAt = 1)
            )
        )
        payloads.forEach { payload ->
            assertTrue(
                "Unexpected keys: ${payload.keys - serverAllowlist}",
                serverAllowlist.containsAll(payload.keys)
            )
            assertEquals(1, payload["schemaVersion"])
            assertTrue(payload["eventType"] is String)
        }
    }
}
