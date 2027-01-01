package com.amtel.autorecharge.data.online

import com.amtel.autorecharge.data.local.AppDatabase
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.repository.CustomerRepository
import com.amtel.autorecharge.domain.repository.CustomerSyncRepository
import com.amtel.autorecharge.domain.repository.DebtRepository
import com.amtel.autorecharge.domain.repository.IgnoredNumberRepository
import com.amtel.autorecharge.domain.repository.TransactionRepository
import com.amtel.autorecharge.domain.repository.UnknownPaymentRepository
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.domain.usecase.ExecuteRechargeUseCase
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DeviceCommandProcessor @Inject constructor(
    private val sessionStore: OnlineSessionStore,
    private val settings: SettingsDataStore,
    private val database: AppDatabase,
    private val customerRepository: CustomerRepository,
    private val transactionRepository: TransactionRepository,
    private val unknownPaymentRepository: UnknownPaymentRepository,
    private val customerSyncRepository: CustomerSyncRepository,
    private val executeRechargeUseCase: ExecuteRechargeUseCase,
    private val ignoredNumberRepository: IgnoredNumberRepository,
    private val debtRepository: DebtRepository
) {
    private val client = DeviceCommandClient()

    suspend fun pullAndExecute(): Int {
        val session = sessionStore.get() ?: return 0
        if (session.passwordChangeRequired || session.deviceId.isBlank()) return 0
        val response = try {
            client.pull(session.sessionCookies, session.deviceId)
        } catch (_: Exception) {
            return 0
        }
        applySettings(response.settings)
        var handled = 0
        for (command in response.commands) {
            val (status, result, error) = execute(command)
            runCatching { client.ack(session.sessionCookies, session.deviceId, command.id, status, result, error) }
            handled++
        }
        return handled
    }

    private suspend fun applySettings(settingsJson: JSONObject) {
        val master = settingsJson.opt("master_enabled")
        if (master is Boolean) settings.setMasterSwitch(master)
        // review_before_send / sound_enabled / sync_enabled are not global DataStore fields in current app; ignore safely.
    }

    private suspend fun execute(command: DeviceCommand): Triple<String, JSONObject?, String?> {
        return try {
            when (command.type) {
                "sync_now" -> {
                    customerSyncRepository.syncNow()
                    Triple("DONE", JSONObject().put("message", "Sync executed"), null)
                }
                "resync" -> {
                    customerSyncRepository.resyncEverything()
                    Triple("DONE", JSONObject().put("message", "Resync executed"), null)
                }
                "set_setting" -> executeSetSetting(command.payload)
                "customer_upsert" -> executeCustomerUpsert(command.payload)
                "unknown_payment_resolve" -> executeUnknownPaymentResolve(command.payload)
                "queue_recharge" -> executeQueueRecharge(command.payload)
                "review_action" -> executeReviewAction(command.payload)
                "ignored_number_change" -> executeIgnoredNumberChange(command.payload)
                "debt_action" -> executeDebtAction(command.payload)
                "dismiss_transaction" -> executeDismissTransaction(command.payload)
                else -> Triple("FAILED", null, "Unsupported command type")
            }
        } catch (e: Exception) {
            Triple("FAILED", null, e.message?.take(300) ?: "Command failed")
        }
    }

    private suspend fun executeSetSetting(payload: JSONObject): Triple<String, JSONObject?, String?> {
        val key = payload.optString("key")
        val value = payload.optBoolean("value")
        when (key) {
            "master_enabled" -> settings.setMasterSwitch(value)
            "review_before_send", "sound_enabled", "sync_enabled" -> {
                // No direct global setting in current app version; acknowledge as unsupported-noop.
                return Triple("FAILED", null, "Setting not supported on this app version")
            }
            else -> return Triple("FAILED", null, "Unsupported setting")
        }
        return Triple("DONE", JSONObject().put("key", key).put("value", value), null)
    }

    private suspend fun executeCustomerUpsert(payload: JSONObject): Triple<String, JSONObject?, String?> {
        val requestedId = payload.optString("id").takeIf { it.isNotBlank() }
        val syncId = requestedId ?: UUID.randomUUID().toString()
        val existing = database.customerDao().getBySyncId(syncId)
        val now = System.currentTimeMillis()
        val entity = CustomerEntity(
            id = existing?.id ?: 0,
            name = payload.optString("name").trim(),
            payingNumber = payload.optString("payingNumber").trim(),
            payingNumber2 = existing?.payingNumber2,
            rechargeNumber = payload.optString("rechargeNumber").trim(),
            plan = PlanType.valueOf(payload.optString("plan")),
            isEnabled = payload.optBoolean("isEnabled", true),
            createdAt = existing?.createdAt ?: now,
            syncId = existing?.syncId ?: syncId,
            entityVersion = existing?.entityVersion ?: 1,
            updatedAt = now,
            deletedAt = existing?.deletedAt,
            serverSequence = existing?.serverSequence ?: 0,
            debtAmount = existing?.debtAmount ?: 0.0
        )
        val savedId = customerRepository.save(entity)
        return Triple("DONE", JSONObject().put("customerId", savedId).put("syncId", entity.syncId), null)
    }

    private suspend fun executeUnknownPaymentResolve(payload: JSONObject): Triple<String, JSONObject?, String?> {
        val unknownPaymentSyncId = payload.optString("unknownPaymentId")
        val action = payload.optString("action")
        val existing = database.unknownPaymentDao().getBySyncId(unknownPaymentSyncId) ?: return Triple("FAILED", null, "Unknown payment not found")
        if (action == "dismiss") {
            unknownPaymentRepository.dismiss(existing.id)
            return Triple("DONE", JSONObject().put("unknownPaymentId", unknownPaymentSyncId).put("action", "dismiss"), null)
        }
        return Triple("FAILED", null, "Unsupported unknown payment action")
    }

    private suspend fun executeQueueRecharge(payload: JSONObject): Triple<String, JSONObject?, String?> {
        val customerSyncId = payload.optString("customerId")
        val amount = payload.optDouble("amount", -1.0)
        if (amount <= 0.0) return Triple("FAILED", null, "Invalid amount")
        val customer = database.customerDao().getBySyncId(customerSyncId) ?: return Triple("FAILED", null, "Customer not found")
        val txId = executeRechargeUseCase(customer, amount, customer.id)
        return Triple("DONE", JSONObject().put("transactionId", txId).put("customerSyncId", customerSyncId).put("amount", amount), null)
    }

    private suspend fun executeReviewAction(payload: JSONObject): Triple<String, JSONObject?, String?> {
        val transactionSyncId = payload.optString("transactionId")
        val action = payload.optString("action")
        val tx = database.transactionDao().getBySyncId(transactionSyncId) ?: return Triple("FAILED", null, "Transaction not found")
        val customerId = tx.customerId ?: return Triple("FAILED", null, "Transaction has no customer")
        val customer = customerRepository.getById(customerId) ?: return Triple("FAILED", null, "Customer not found")
        val queuedId = executeRechargeUseCase(customer, tx.amount, customerId)
        return Triple("DONE", JSONObject().put("action", action).put("sourceTransactionId", transactionSyncId).put("queuedTransactionId", queuedId), null)
    }

    private suspend fun executeIgnoredNumberChange(payload: JSONObject): Triple<String, JSONObject?, String?> {
        val action = payload.optString("action")
        val normalizedNumber = payload.optString("normalizedNumber")
        if (normalizedNumber.isBlank()) return Triple("FAILED", null, "Missing number")
        val existing = ignoredNumberRepository.getByNumber(normalizedNumber)
        if (action == "remove") {
            if (existing != null) ignoredNumberRepository.delete(existing)
            return Triple("DONE", JSONObject().put("action", "remove").put("normalizedNumber", normalizedNumber), null)
        }
        if (action == "add") {
            if (existing == null) {
                ignoredNumberRepository.insert(com.amtel.autorecharge.data.local.entity.IgnoredNumberEntity(
                    normalizedNumber = normalizedNumber,
                    senderName = payload.optString("senderName").takeIf { it.isNotBlank() } ?: "",
                    ignoredAt = System.currentTimeMillis()
                ))
            }
            return Triple("DONE", JSONObject().put("action", "add").put("normalizedNumber", normalizedNumber), null)
        }
        return Triple("FAILED", null, "Unsupported ignored number action")
    }

    private suspend fun executeDebtAction(payload: JSONObject): Triple<String, JSONObject?, String?> {
        val customerSyncId = payload.optString("customerId")
        val action = payload.optString("action")
        val amount = payload.optDouble("amount", -1.0)
        val note = payload.optString("note").takeIf { it.isNotBlank() }
        val customer = database.customerDao().getBySyncId(customerSyncId) ?: return Triple("FAILED", null, "Customer not found")
        val result = when (action) {
            "add_debt" -> debtRepository.addDebt(customer.id, amount, note)
            "record_payment" -> debtRepository.recordPayment(customer.id, amount, note)
            "set_balance" -> { debtRepository.setDebt(customer.id, amount, note); null }
            else -> return Triple("FAILED", null, "Unsupported debt action")
        }
        return Triple("DONE", JSONObject().put("action", action).put("customerId", customerSyncId).put("amount", amount), null)
    }

    private suspend fun executeDismissTransaction(payload: JSONObject): Triple<String, JSONObject?, String?> {
        val transactionSyncId = payload.optString("transactionId")
        val tx = database.transactionDao().getBySyncId(transactionSyncId) ?: return Triple("FAILED", null, "Transaction not found")
        transactionRepository.updateStatus(tx.id, TransactionStatus.DISMISSED, "Dismissed from website")
        return Triple("DONE", JSONObject().put("transactionId", transactionSyncId), null)
    }
}
