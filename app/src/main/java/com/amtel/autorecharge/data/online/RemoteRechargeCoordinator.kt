package com.amtel.autorecharge.data.online

import com.amtel.autorecharge.data.local.AmtelSimReadiness
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.domain.model.RechargeRequest
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.domain.repository.TransactionRepository
import com.amtel.autorecharge.domain.usecase.RemoteRechargePolicy
import com.amtel.autorecharge.service.UssdQueueManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Applies phone-to-phone recharge requests to this phone.
 *
 * A request is claimed atomically on the server first, so two phones can never execute the
 * same request. The transaction is then re-read from this phone's local database and only its
 * own stored customer, number, plan, and amount are used. Accepted requests go through
 * [UssdQueueManager], which keeps the master-switch, SIM, overlay, and USSD safeguards.
 */
@Singleton
class RemoteRechargeCoordinator @Inject constructor(
    private val authRepository: OnlineAuthRepository,
    private val transactionRepository: TransactionRepository,
    private val ussdQueueManager: UssdQueueManager,
    private val settings: SettingsDataStore,
    private val sessionStore: OnlineSessionStore,
    private val connectivityMonitor: ConnectivityMonitor,
    private val notifier: com.amtel.autorecharge.domain.usecase.SmsNotifier
) {
    private val mutex = Mutex()

    /** Returns the number of requests accepted into the local recharge queue. */
    suspend fun pollAndExecute(): Int = mutex.withLock {
        val session = sessionStore.get() ?: return 0
        if (session.passwordChangeRequired || session.deviceId.isBlank()) return 0
        if (!connectivityMonitor.online.value) return 0
        if (!settings.masterSwitch.first()) return 0
        val subscriptionId = settings.amtelSubscriptionId.first()
        val notOnDevice = settings.amtelSimNotOnDevice.first()
        if (!AmtelSimReadiness.isReady(subscriptionId, notOnDevice)) return 0

        val pending = authRepository.pendingRemoteRecharges().getOrElse { return 0 }
        var accepted = 0
        for (request in pending) {
            val transaction = transactionRepository.getBySyncId(request.transactionSyncId)
            if (request.status == "CLAIMED") {
                settleLeftoverClaim(request, transaction)
                continue
            }
            // Wait for the transaction and the version that the source phone saw; the
            // request stays pending and is retried on the next poll.
            if (transaction == null) continue
            if (transaction.updatedAt < request.expectedUpdatedAt) continue

            val claimed = authRepository.claimRemoteRecharge(request.id).getOrNull() ?: continue
            val current = transactionRepository.getBySyncId(claimed.transactionSyncId) ?: continue
            if (current.updatedAt < claimed.expectedUpdatedAt) {
                // Never execute against an older local copy than the requester saw.
                authRepository.reportRemoteRecharge(
                    request.id,
                    accepted = false,
                    message = "This phone has an older copy of the transaction. Sync it and send the request again."
                )
                continue
            }
            val rejection = RemoteRechargePolicy.rejectionReason(current.status, current.amount)
            if (rejection != null) {
                authRepository.reportRemoteRecharge(request.id, accepted = false, message = rejection)
                continue
            }
            transactionRepository.updateStatus(current.id, TransactionStatus.QUEUED)
            ussdQueueManager.enqueue(
                RechargeRequest(
                    transactionId = current.id,
                    customerName = current.customerName,
                    payingNumber = current.payingNumber,
                    rechargeNumber = current.rechargeNumber,
                    amount = current.amount,
                    plan = current.plan,
                    ussdCode = current.ussdCode,
                    requireOverlay = true
                )
            )
            authRepository.reportRemoteRecharge(request.id, accepted = true)
            notifier.showPaymentNotification(
                "Remote recharge queued",
                "Another phone asked this phone to send a recharge.",
                "transactions"
            )
            accepted++
        }
        accepted
    }

    /**
     * A claim left behind by a process death is resolved from local state instead of staying
     * stuck: accepted if the recharge was queued or sent, rejected otherwise. A rejected
     * claim is never retried automatically, because a send may have happened without a record.
     */
    private suspend fun settleLeftoverClaim(
        request: RemoteRechargeRequest,
        transaction: com.amtel.autorecharge.data.local.entity.TransactionEntity?
    ) {
        val handled = transaction != null && transaction.status in HANDLED_STATUSES
        val message = when {
            transaction == null -> "The transaction is not on this phone."
            handled -> null
            else -> "The recharge was not queued on this phone. Check the Amtel account before sending it again."
        }
        authRepository.reportRemoteRecharge(request.id, accepted = handled, message = message)
    }

    private companion object {
        val HANDLED_STATUSES = setOf(
            TransactionStatus.QUEUED,
            TransactionStatus.SENDING,
            TransactionStatus.SENT,
            TransactionStatus.CONFIRMED
        )
    }
}
