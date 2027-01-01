package com.amtel.autorecharge.data.repository

import androidx.room.withTransaction
import com.amtel.autorecharge.data.local.AppDatabase
import com.amtel.autorecharge.data.local.entity.AmtelSalesEventEntity
import com.amtel.autorecharge.data.local.entity.DebtEventEntity
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity
import com.amtel.autorecharge.data.local.entity.ExternalRechargeEntity
import com.amtel.autorecharge.data.local.entity.IgnoredNumberEntity
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.data.online.PulledCustomerEvent
import com.amtel.autorecharge.data.sync.SyncEventOutbox
import com.amtel.autorecharge.data.sync.SyncPayloadSanitizer
import com.amtel.autorecharge.data.sync.SyncRemoteMerge
import com.amtel.autorecharge.domain.sync.SyncConflictPolicy
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.TransactionStatus
import org.json.JSONObject
import java.util.UUID

/**
 * Applies remote sync events to the local Room read model.
 *
 * Conflict rule (latest-edit-wins): a remote event replaces local state only when its
 * `updatedAt` is newer; equal timestamps fall back to the higher `entityVersion` and then
 * the higher server sequence. When a local edit is still pending and a newer remote version
 * arrives, the local row is preserved, rebased to `remoteVersion + 1`, and queued again.
 * Applying a remote event never enqueues USSD, processes SMS, notifies, or recharges.
 */
internal class CustomerSyncRoomApplier(
    private val database: AppDatabase
) {
    private val customerDao = database.customerDao()
    private val outboxDao = database.customerSyncOutboxDao()
    private val stateDao = database.customerSyncStateDao()
    private val transactionDao = database.transactionDao()
    private val unknownPaymentDao = database.unknownPaymentDao()
    private val ignoredNumberDao = database.ignoredNumberDao()
    private val externalRechargeDao = database.externalRechargeDao()
    private val amtelSalesEventDao = database.amtelSalesEventDao()
    private val debtEventDao = database.debtEventDao()

    suspend fun applyResponse(
        acknowledgedEventIds: List<String>,
        events: List<PulledCustomerEvent>,
        cursor: Long,
        syncedAt: Long = System.currentTimeMillis(),
        localDeviceId: String? = null
    ) {
        database.withTransaction {
            if (acknowledgedEventIds.isNotEmpty()) outboxDao.deleteByIds(acknowledgedEventIds)
            val acknowledged = acknowledgedEventIds.toHashSet()
            for (event in events) applyRemoteEvent(event, acknowledged, localDeviceId)
            stateDao.updateCursor(cursor, syncedAt)
        }
    }

    private suspend fun applyRemoteEvent(
        event: PulledCustomerEvent,
        acknowledged: Set<String>,
        localDeviceId: String?
    ) {
        // This device already applied its own mutation locally; re-applying the server echo
        // would overwrite device-local fields (customer id, USSD display code, raw SMS).
        if (event.eventId in acknowledged) return
        if (!localDeviceId.isNullOrBlank() && event.deviceId == localDeviceId) return
        when (event.entityType) {
            CustomerSyncOutboxEntity.ENTITY_CUSTOMER -> applyCustomer(event)
            CustomerSyncOutboxEntity.ENTITY_TRANSACTION -> applyTransaction(event)
            CustomerSyncOutboxEntity.ENTITY_UNKNOWN_PAYMENT -> applyUnknownPayment(event)
            CustomerSyncOutboxEntity.ENTITY_IGNORED_NUMBER -> applyIgnoredNumber(event)
            CustomerSyncOutboxEntity.ENTITY_EXTERNAL_RECHARGE -> applyExternalRecharge(event)
            ENTITY_AMTEL_SALES_EVENT -> applyAmtelSalesEvent(event)
            CustomerSyncOutboxEntity.ENTITY_DEBT_EVENT -> applyDebtEvent(event)
            else -> return
        }
    }

    private suspend fun applyCustomer(event: PulledCustomerEvent) {
        val current = customerDao.getBySyncId(event.entityId)
        val hasPendingLocalChanges = outboxDao.countForEntity(event.entityId) > 0
        if (current != null) {
            val remoteWins = remoteWins(current.updatedAt, current.entityVersion, current.serverSequence, event)
            if (hasPendingLocalChanges && !remoteWins) {
                if (event.entityVersion > current.entityVersion) {
                    outboxDao.deleteForEntity(event.entityId)
                    val rebased = current.copy(entityVersion = event.entityVersion + 1)
                    customerDao.update(rebased)
                    enqueueCustomerLocal(rebased, if (rebased.deletedAt == null) "upsert" else "delete")
                }
                return
            }
            if (!remoteWins) return
            if (hasPendingLocalChanges) outboxDao.deleteForEntity(event.entityId)
        }
        when (event.operation) {
            "upsert" -> {
                val payload = checkNotNull(event.payload) { "Customer upsert payload is missing." }
                val customer = CustomerEntity(
                    id = current?.id ?: 0,
                    name = payload.getString("name"),
                    payingNumber = payload.getString("payingNumber"),
                    payingNumber2 = if (payload.isNull("payingNumber2")) null else payload.getString("payingNumber2"),
                    rechargeNumber = payload.getString("rechargeNumber"),
                    plan = PlanType.valueOf(payload.getString("plan")),
                    isEnabled = payload.getBoolean("isEnabled"),
                    createdAt = payload.getLong("createdAt"),
                    syncId = event.entityId,
                    entityVersion = event.entityVersion,
                    updatedAt = event.updatedAt,
                    deletedAt = null,
                    serverSequence = event.sequence,
                    debtAmount = payload.optDouble("debtAmount", 0.0).coerceAtLeast(0.0)
                )
                val numberTakenByAnother = listOfNotNull(
                    customer.payingNumber.takeIf { it.isNotBlank() },
                    customer.payingNumber2?.takeIf { it.isNotBlank() },
                    customer.rechargeNumber.takeIf { it.isNotBlank() }
                ).any { number ->
                    customerDao.findByNumber(number).any { it.syncId != customer.syncId }
                }
                // Two offline devices can create customers with the same number. Keep both rows so
                // nothing is lost, but pause the duplicate: matching stays ambiguous (null) until
                // an operator deletes or fixes one, so no payment is recharged to a guessed number.
                val toSave = if (numberTakenByAnother) customer.copy(isEnabled = false) else customer
                if (current == null) customerDao.insert(toSave) else customerDao.update(toSave)
            }
            "delete" -> {
                val existing = current ?: return
                customerDao.update(
                    existing.copy(
                        entityVersion = event.entityVersion,
                        updatedAt = event.updatedAt,
                        deletedAt = event.updatedAt,
                        serverSequence = event.sequence
                    )
                )
            }
        }
    }

    private suspend fun applyTransaction(event: PulledCustomerEvent) {
        val current = transactionDao.getBySyncId(event.entityId)
        val hasPendingLocal = outboxDao.countForEntity(event.entityId) > 0
        if (current != null) {
            val remoteWins = remoteWins(current.updatedAt, current.syncVersion, 0, event)
            if (hasPendingLocal && !remoteWins) {
                if (event.entityVersion > current.syncVersion) rebaseTransaction(current, event)
                return
            }
            if (!remoteWins) return
            if (hasPendingLocal) outboxDao.deleteForEntity(event.entityId)
        }
        if (event.operation != "upsert") return
        val payload = checkNotNull(event.payload) { "Transaction payload is missing." }
        val remote = TransactionEntity(
            id = current?.id ?: 0,
            uniqueKey = payload.optString("uniqueKey").ifBlank { "SYNC_${event.entityId}" },
            provider = payload.optString("provider", "UNKNOWN"),
            customerId = null,
            customerName = payload.optString("customerName", ""),
            payingNumber = payload.optString("payingNumber", ""),
            rechargeNumber = payload.optString("rechargeNumber", ""),
            amount = payload.optDouble("amount", 0.0),
            plan = runCatching { PlanType.valueOf(payload.optString("plan", "BULAAL")) }.getOrDefault(PlanType.BULAAL),
            ussdCode = "PIN",
            status = runCatching { TransactionStatus.valueOf(payload.optString("status", "FAILED")) }
                .getOrDefault(TransactionStatus.FAILED),
            amtelConfirmationRef = payload.optNullableString("amtelConfirmationRef"),
            errorMessage = payload.optNullableString("errorMessage"),
            rawSms = "",
            timestamp = payload.optLong("timestamp", event.updatedAt),
            providerEventTimestamp = payload.optNullableLong("providerEventTimestamp"),
            receivedAt = payload.optLong("receivedAt", payload.optLong("timestamp", event.updatedAt)),
            fingerprint = payload.optString("fingerprint", ""),
            sentAt = payload.optNullableLong("sentAt"),
            syncId = event.entityId,
            syncVersion = event.entityVersion,
            updatedAt = event.updatedAt,
            deletedAt = null,
            // Any pulled transaction is history here, never local USSD work. This also
            // covers older servers that do not return an origin deviceId.
            remoteApplied = true
        )
        if (current == null) {
            val byKey = transactionDao.getByUniqueKey(remote.uniqueKey)
            if (byKey != null) {
                if (remoteWins(byKey.updatedAt, byKey.syncVersion, 0, event)) {
                    transactionDao.update(
                        SyncRemoteMerge.transaction(byKey, remote.copy(syncId = byKey.syncId))
                    )
                }
                return
            }
            // Preserve duplicate-payment protection: never create a second local row for a
            // payment fingerprint that is already stored as a transaction or unknown payment.
            if (remote.fingerprint.isNotBlank() &&
                (transactionDao.getByFingerprint(remote.fingerprint) != null ||
                    unknownPaymentDao.getByFingerprint(remote.fingerprint) != null)
            ) {
                return
            }
            transactionDao.insert(remote)
        } else {
            transactionDao.update(SyncRemoteMerge.transaction(current, remote))
        }
    }

    private suspend fun rebaseTransaction(current: TransactionEntity, event: PulledCustomerEvent) {
        outboxDao.deleteForEntity(event.entityId)
        val rebased = current.copy(syncVersion = event.entityVersion + 1, updatedAt = System.currentTimeMillis())
        transactionDao.update(rebased)
        SyncEventOutbox.enqueue(
            outboxDao,
            CustomerSyncOutboxEntity.ENTITY_TRANSACTION,
            rebased.syncId,
            "upsert",
            rebased.syncVersion,
            transactionPayload(rebased)
        )
    }

    private suspend fun applyUnknownPayment(event: PulledCustomerEvent) {
        val current = unknownPaymentDao.getBySyncId(event.entityId)
        val hasPendingLocal = outboxDao.countForEntity(event.entityId) > 0
        if (current != null) {
            val remoteWins = remoteWins(current.updatedAt, current.syncVersion, 0, event)
            if (hasPendingLocal && !remoteWins) {
                if (event.entityVersion > current.syncVersion) {
                    outboxDao.deleteForEntity(event.entityId)
                    val rebased = current.copy(syncVersion = event.entityVersion + 1, updatedAt = System.currentTimeMillis())
                    unknownPaymentDao.update(rebased)
                    SyncEventOutbox.enqueue(
                        outboxDao,
                        CustomerSyncOutboxEntity.ENTITY_UNKNOWN_PAYMENT,
                        rebased.syncId,
                        "upsert",
                        rebased.syncVersion,
                        unknownPaymentPayload(rebased)
                    )
                }
                return
            }
            if (!remoteWins) return
            if (hasPendingLocal) outboxDao.deleteForEntity(event.entityId)
        }
        if (event.operation != "upsert") return
        val p = checkNotNull(event.payload) { "Unknown payment payload is missing." }
        val remote = UnknownPaymentEntity(
            id = current?.id ?: 0,
            uniqueKey = p.optString("uniqueKey").ifBlank { "SYNC_${event.entityId}" },
            provider = p.optString("provider", "UNKNOWN"),
            senderName = p.optString("senderName", ""),
            payingNumber = p.optString("payingNumber", ""),
            amount = p.optDouble("amount", 0.0),
            rawSms = "",
            isDismissed = p.optBoolean("isDismissed", false),
            timestamp = p.optLong("timestamp", event.updatedAt),
            providerEventTimestamp = p.optNullableLong("providerEventTimestamp"),
            receivedAt = p.optLong("receivedAt", p.optLong("timestamp", event.updatedAt)),
            fingerprint = p.optString("fingerprint", ""),
            syncId = event.entityId,
            syncVersion = event.entityVersion,
            updatedAt = event.updatedAt,
            deletedAt = if (p.optBoolean("deleted", false)) event.updatedAt else null
        )
        if (current == null) {
            val byKey = unknownPaymentDao.getByUniqueKey(remote.uniqueKey)
            if (byKey != null) {
                if (remoteWins(byKey.updatedAt, byKey.syncVersion, 0, event)) {
                    unknownPaymentDao.update(
                        SyncRemoteMerge.unknownPayment(byKey, remote.copy(syncId = byKey.syncId))
                    )
                }
                return
            }
            if (remote.fingerprint.isNotBlank() &&
                (transactionDao.getByFingerprint(remote.fingerprint) != null ||
                    unknownPaymentDao.getByFingerprint(remote.fingerprint) != null)
            ) {
                return
            }
            unknownPaymentDao.insert(remote)
        } else {
            unknownPaymentDao.update(SyncRemoteMerge.unknownPayment(current, remote))
        }
    }

    private suspend fun applyIgnoredNumber(event: PulledCustomerEvent) {
        val current = ignoredNumberDao.getBySyncId(event.entityId)
        val hasPendingLocal = outboxDao.countForEntity(event.entityId) > 0
        if (current != null) {
            val remoteWins = remoteWins(current.updatedAt, current.syncVersion, 0, event)
            if (hasPendingLocal && !remoteWins) {
                if (event.entityVersion > current.syncVersion) {
                    outboxDao.deleteForEntity(event.entityId)
                    val rebased = current.copy(syncVersion = event.entityVersion + 1, updatedAt = System.currentTimeMillis())
                    ignoredNumberDao.update(rebased)
                    SyncEventOutbox.enqueue(
                        outboxDao,
                        CustomerSyncOutboxEntity.ENTITY_IGNORED_NUMBER,
                        rebased.syncId,
                        "upsert",
                        rebased.syncVersion,
                        ignoredPayload(rebased)
                    )
                }
                return
            }
            if (!remoteWins) return
            if (hasPendingLocal) outboxDao.deleteForEntity(event.entityId)
        }
        if (event.operation != "upsert") return
        val p = checkNotNull(event.payload) { "Ignored number payload is missing." }
        val normalizedNumber = p.optString("normalizedNumber", "")
        if (p.optBoolean("deleted", false)) {
            val existing = current ?: if (normalizedNumber.isNotBlank()) ignoredNumberDao.getByNumber(normalizedNumber) else null
            if (existing != null) {
                ignoredNumberDao.update(
                    existing.copy(
                        deletedAt = event.updatedAt,
                        updatedAt = event.updatedAt,
                        syncVersion = event.entityVersion
                    )
                )
            }
            return
        }
        val remote = IgnoredNumberEntity(
            normalizedNumber = normalizedNumber,
            senderName = p.optString("senderName", ""),
            ignoredAt = p.optLong("ignoredAt", event.updatedAt),
            syncId = event.entityId,
            syncVersion = event.entityVersion,
            updatedAt = event.updatedAt,
            deletedAt = null
        )
        val byNumber = ignoredNumberDao.getByNumber(remote.normalizedNumber)
        if (current == null && byNumber == null) {
            ignoredNumberDao.insert(remote)
        } else {
            val target = current ?: byNumber ?: remote
            ignoredNumberDao.update(remote.copy(normalizedNumber = target.normalizedNumber))
        }
    }

    private suspend fun applyExternalRecharge(event: PulledCustomerEvent) {
        val current = externalRechargeDao.getBySyncId(event.entityId)
        val hasPendingLocal = outboxDao.countForEntity(event.entityId) > 0
        if (current != null) {
            val remoteWins = remoteWins(current.updatedAt, current.syncVersion, 0, event)
            if (hasPendingLocal && !remoteWins) {
                if (event.entityVersion > current.syncVersion) {
                    outboxDao.deleteForEntity(event.entityId)
                    val rebased = current.copy(syncVersion = event.entityVersion + 1, updatedAt = System.currentTimeMillis())
                    externalRechargeDao.update(rebased)
                    SyncEventOutbox.enqueue(
                        outboxDao,
                        CustomerSyncOutboxEntity.ENTITY_EXTERNAL_RECHARGE,
                        rebased.syncId,
                        "upsert",
                        rebased.syncVersion,
                        externalRechargePayload(rebased)
                    )
                }
                return
            }
            if (!remoteWins) return
            if (hasPendingLocal) outboxDao.deleteForEntity(event.entityId)
        }
        if (event.operation != "upsert") return
        val p = checkNotNull(event.payload) { "External recharge payload is missing." }
        val remote = ExternalRechargeEntity(
            id = current?.id ?: 0,
            confirmationRef = p.optString("confirmationRef", ""),
            rechargeNumber = p.optString("rechargeNumber", ""),
            amount = p.optDouble("amount", 0.0),
            newEvcBalance = p.optDouble("newEvcBalance", 0.0),
            timestamp = p.optLong("timestamp", event.updatedAt),
            providerEventTimestamp = p.optNullableLong("providerEventTimestamp"),
            receivedAt = p.optLong("receivedAt", p.optLong("timestamp", event.updatedAt)),
            syncId = event.entityId,
            syncVersion = event.entityVersion,
            updatedAt = event.updatedAt,
            deletedAt = null
        )
        if (current == null) {
            if (remote.confirmationRef.isNotBlank() &&
                externalRechargeDao.getByConfirmationRef(remote.confirmationRef) != null
            ) {
                return
            }
            externalRechargeDao.insert(remote)
        } else {
            externalRechargeDao.update(remote)
        }
    }

    private suspend fun applyDebtEvent(event: PulledCustomerEvent) {
        if (debtEventDao.getBySyncId(event.entityId) != null) return
        if (event.operation != "upsert") return
        val p = checkNotNull(event.payload) { "Debt event payload is missing." }
        val customerSyncId = p.optString("customerRef", "")
        val customer = if (customerSyncId.isNotBlank()) customerDao.getBySyncId(customerSyncId) else null
        if (customer == null) return
        val remote = DebtEventEntity(
            id = 0,
            customerId = customer.id,
            timestamp = p.optLong("timestamp", event.updatedAt),
            amount = p.optDouble("amount", 0.0),
            balanceBefore = p.optDouble("balanceBefore", 0.0),
            balanceAfter = p.optDouble("balanceAfter", 0.0),
            type = p.optString("type", ""),
            note = if (p.has("note") && !p.isNull("note")) p.optString("note") else null,
            syncId = event.entityId,
            syncVersion = event.entityVersion,
            updatedAt = event.updatedAt,
            deletedAt = null
        )
        debtEventDao.insert(remote)
    }

    private suspend fun applyAmtelSalesEvent(event: PulledCustomerEvent) {
        if (amtelSalesEventDao.getBySyncId(event.entityId) != null) return
        if (event.operation != "upsert") return
        val p = checkNotNull(event.payload) { "Amtel sales payload is missing." }
        val remote = AmtelSalesEventEntity(
            id = 0,
            eventRef = p.optString("eventRef", ""),
            reversedRef = p.optNullableString("reversedRef"),
            rechargeNumber = p.optNullableString("rechargeNumber"),
            amount = p.optDouble("amount", 0.0),
            isReversal = p.optBoolean("isReversal", false),
            timestamp = p.optLong("timestamp", event.updatedAt),
            providerEventTimestamp = p.optNullableLong("providerEventTimestamp"),
            receivedAt = p.optLong("receivedAt", p.optLong("timestamp", event.updatedAt)),
            syncId = event.entityId,
            syncVersion = event.entityVersion,
            updatedAt = event.updatedAt,
            deletedAt = null
        )
        if (remote.eventRef.isNotBlank() && amtelSalesEventDao.getByEventRef(remote.eventRef) != null) return
        amtelSalesEventDao.insert(remote)
    }

    private fun remoteWins(localUpdatedAt: Long, localVersion: Int, localSeq: Long, event: PulledCustomerEvent): Boolean =
        SyncConflictPolicy.remoteWins(
            localUpdatedAt = localUpdatedAt,
            localVersion = localVersion,
            localSequence = localSeq,
            remoteUpdatedAt = event.updatedAt,
            remoteVersion = event.entityVersion,
            remoteSequence = event.sequence
        )

    private suspend fun enqueueCustomerLocal(customer: CustomerEntity, operation: String) {
        val payload = if (operation == "delete") null else JSONObject()
            .put("name", customer.name)
            .put("payingNumber", customer.payingNumber)
            .put("payingNumber2", customer.payingNumber2 ?: JSONObject.NULL)
            .put("rechargeNumber", customer.rechargeNumber)
            .put("plan", customer.plan.name)
            .put("isEnabled", customer.isEnabled)
            .put("createdAt", customer.createdAt)
            .put("updatedAt", customer.updatedAt)
            .put("debtAmount", customer.debtAmount)
        outboxDao.coalesceAndInsert(
            CustomerSyncOutboxEntity(
                eventId = UUID.randomUUID().toString(),
                entityId = customer.syncId,
                entityType = CustomerSyncOutboxEntity.ENTITY_CUSTOMER,
                operation = operation,
                entityVersion = customer.entityVersion,
                payload = payload?.toString(),
                createdAt = System.currentTimeMillis()
            )
        )
    }

    companion object {
        const val ENTITY_AMTEL_SALES_EVENT = "amtel_sales_event"

        fun transactionPayload(tx: TransactionEntity): JSONObject = JSONObject(SyncPayloadSanitizer.transaction(tx))

        fun unknownPaymentPayload(p: UnknownPaymentEntity): JSONObject = JSONObject(SyncPayloadSanitizer.unknownPayment(p))

        fun ignoredPayload(n: IgnoredNumberEntity): JSONObject = JSONObject(SyncPayloadSanitizer.ignoredNumber(n))

        fun externalRechargePayload(r: ExternalRechargeEntity): JSONObject = JSONObject(SyncPayloadSanitizer.externalRecharge(r))

        fun amtelSalesPayload(e: AmtelSalesEventEntity): JSONObject = JSONObject(SyncPayloadSanitizer.amtelSalesEvent(e))

    }
}

private fun JSONObject.optNullableString(key: String): String? =
    if (has(key) && !isNull(key)) optString(key) else null

private fun JSONObject.optNullableLong(key: String): Long? =
    if (has(key) && !isNull(key)) optLong(key) else null
