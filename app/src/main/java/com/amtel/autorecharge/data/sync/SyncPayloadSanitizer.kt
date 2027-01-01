package com.amtel.autorecharge.data.sync

import com.amtel.autorecharge.data.local.entity.AmtelSalesEventEntity
import com.amtel.autorecharge.data.local.entity.DebtEventEntity
import com.amtel.autorecharge.data.local.entity.ExternalRechargeEntity
import com.amtel.autorecharge.data.local.entity.IgnoredNumberEntity
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity

/**
 * Builds the sanitized payload for each synchronized entity type.
 *
 * Only fields on the server allowlist are emitted. Raw SMS bodies, PINs, exact USSD
 * codes, SIM subscription IDs, local auto-increment IDs, and credentials are never
 * included. Null values are omitted.
 */
object SyncPayloadSanitizer {

    fun transaction(tx: TransactionEntity): Map<String, Any> = mapOf(
        "schemaVersion" to 1,
        "eventType" to "transaction_upsert",
        "uniqueKey" to tx.uniqueKey,
        "provider" to tx.provider,
        "customerName" to tx.customerName,
        "payingNumber" to tx.payingNumber,
        "rechargeNumber" to tx.rechargeNumber,
        "amount" to tx.amount,
        "plan" to tx.plan.name,
        "status" to tx.status.name,
        "timestamp" to tx.timestamp,
        "receivedAt" to tx.receivedAt,
        "fingerprint" to tx.fingerprint,
        "updatedAt" to tx.updatedAt
    ) + optional(
        "amtelConfirmationRef" to tx.amtelConfirmationRef,
        "errorMessage" to tx.errorMessage,
        "providerEventTimestamp" to tx.providerEventTimestamp,
        "sentAt" to tx.sentAt
    )

    fun unknownPayment(p: UnknownPaymentEntity): Map<String, Any> = mapOf(
        "schemaVersion" to 1,
        "eventType" to "unknown_payment_upsert",
        "uniqueKey" to p.uniqueKey,
        "provider" to p.provider,
        "senderName" to p.senderName,
        "payingNumber" to p.payingNumber,
        "amount" to p.amount,
        "isDismissed" to p.isDismissed,
        "timestamp" to p.timestamp,
        "receivedAt" to p.receivedAt,
        "fingerprint" to p.fingerprint,
        "updatedAt" to p.updatedAt,
        "deleted" to (p.deletedAt != null)
    ) + optional("providerEventTimestamp" to p.providerEventTimestamp)

    fun ignoredNumber(n: IgnoredNumberEntity): Map<String, Any> = mapOf(
        "schemaVersion" to 1,
        "eventType" to "ignored_number_upsert",
        "normalizedNumber" to n.normalizedNumber,
        "senderName" to n.senderName,
        "ignoredAt" to n.ignoredAt,
        "updatedAt" to n.updatedAt,
        "deleted" to (n.deletedAt != null)
    )

    fun externalRecharge(r: ExternalRechargeEntity): Map<String, Any> = mapOf(
        "schemaVersion" to 1,
        "eventType" to "external_recharge_upsert",
        "confirmationRef" to r.confirmationRef,
        "rechargeNumber" to r.rechargeNumber,
        "amount" to r.amount,
        "newEvcBalance" to r.newEvcBalance,
        "timestamp" to r.timestamp,
        "receivedAt" to r.receivedAt,
        "updatedAt" to r.updatedAt
    ) + optional("providerEventTimestamp" to r.providerEventTimestamp)

    fun debtEvent(e: DebtEventEntity, customerSyncId: String): Map<String, Any> = mapOf(
        "schemaVersion" to 1,
        "eventType" to "debt_event_upsert",
        "customerRef" to customerSyncId,
        "type" to e.type,
        "amount" to e.amount,
        "balanceBefore" to e.balanceBefore,
        "balanceAfter" to e.balanceAfter,
        "timestamp" to e.timestamp,
        "updatedAt" to (if (e.updatedAt > 0) e.updatedAt else e.timestamp)
    ) + optional("note" to e.note)

    fun amtelSalesEvent(e: AmtelSalesEventEntity): Map<String, Any> = mapOf(
        "schemaVersion" to 1,
        "eventType" to "amtel_sale_upsert",
        "eventRef" to e.eventRef,
        "amount" to e.amount,
        "isReversal" to e.isReversal,
        "timestamp" to e.timestamp,
        "receivedAt" to e.receivedAt,
        "updatedAt" to e.updatedAt
    ) + optional(
        "reversedRef" to e.reversedRef,
        "rechargeNumber" to e.rechargeNumber,
        "providerEventTimestamp" to e.providerEventTimestamp
    )

    private fun optional(vararg entries: Pair<String, Any?>): Map<String, Any> =
        entries.mapNotNull { (key, value) -> value?.let { key to it } }.toMap()
}
