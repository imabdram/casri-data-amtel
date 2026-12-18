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
    private val connectivityMonitor: ConnectivityMonitor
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
            // Wait for the transaction to arrive through sync instead of rejecting the
            // request; it stays pending and is retried on the next poll.
            if (transactionRepository.getBySyncId(request.transactionSyncId) == null) continue
            val claimed = authRepository.claimRemoteRecharge(request.id).getOrNull() ?: continue
            val transaction = transactionRepository.getBySyncId(claimed.transactionSyncId) ?: continue
            val rejection = RemoteRechargePolicy.rejectionReason(transaction.status, transaction.amount)
            if (rejection != null) {
                authRepository.reportRemoteRecharge(request.id, accepted = false, message = rejection)
                continue
            }
            transactionRepository.updateStatus(transaction.id, TransactionStatus.QUEUED)
            ussdQueueManager.enqueue(
                RechargeRequest(
                    transactionId = transaction.id,
                    customerName = transaction.customerName,
                    payingNumber = transaction.payingNumber,
                    rechargeNumber = transaction.rechargeNumber,
                    amount = transaction.amount,
                    plan = transaction.plan,
                    ussdCode = transaction.ussdCode,
                    requireOverlay = true
                )
            )
            authRepository.reportRemoteRecharge(request.id, accepted = true)
            accepted++
        }
        accepted
    }
}
