package com.amtel.autorecharge.service

import android.util.Log
import com.amtel.autorecharge.data.local.AmtelSimReadiness
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.domain.model.RechargeRequest
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.domain.repository.TransactionRepository
import com.amtel.autorecharge.domain.usecase.RechargeOverlayController
import com.amtel.autorecharge.domain.usecase.RechargeQueue
import com.amtel.autorecharge.domain.usecase.RechargeSettings
import com.amtel.autorecharge.domain.usecase.RemoteRechargeForwarder
import com.amtel.autorecharge.domain.usecase.SmsNotifier
import com.amtel.autorecharge.domain.usecase.UssdDispatcher
import com.amtel.autorecharge.domain.ussd.UssdFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UssdQueueManager internal constructor(
    private val transactionRepository: TransactionRepository,
    private val settings: RechargeSettings,
    private val notificationHelper: SmsNotifier,
    private val dispatcher: UssdDispatcher,
    private val overlayController: RechargeOverlayController,
    private val scope: CoroutineScope,
    private val remoteForwarder: RemoteRechargeForwarder = NoopRemoteRechargeForwarder
) : RechargeQueue {

    @Inject
    constructor(
        transactionRepository: TransactionRepository,
        settings: RechargeSettings,
        notificationHelper: SmsNotifier,
        dispatcher: UssdDispatcher,
        overlayController: RechargeOverlayController,
        remoteForwarder: RemoteRechargeForwarder
    ) : this(
        transactionRepository,
        settings,
        notificationHelper,
        dispatcher,
        overlayController,
        CoroutineScope(SupervisorJob() + Dispatchers.IO),
        remoteForwarder
    )

    private val queue = Channel<RechargeRequest>(Channel.UNLIMITED)

    init {
        scope.launch {
            try {
                recoverQueue()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                Log.e("UssdQueueManager", "Queue recovery failed; continuing with consumer loop", error)
            }
            for (request in queue) {
                try {
                    process(request)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Throwable) {
                    // A failed overlay or telephony call must not kill the FIFO consumer.
                    markFailed(request, error.message ?: "Recharge processing failed")
                }
            }
        }
    }

    /** Recover safe queued work and fail requests whose dispatch outcome is uncertain. */
    private suspend fun recoverQueue() {
        transactionRepository.getSending().forEach { tx ->
            markFailed(
                RechargeRequest(
                    transactionId = tx.id,
                    customerName = tx.customerName,
                    payingNumber = tx.payingNumber,
                    rechargeNumber = tx.rechargeNumber,
                    amount = tx.amount,
                    plan = tx.plan,
                    ussdCode = tx.ussdCode
                ),
                "The app stopped while this recharge was being sent. Check the Amtel account before retrying."
            )
        }
        transactionRepository.getSent().forEach { tx ->
            val sentAt = tx.sentAt ?: System.currentTimeMillis()
            transactionRepository.setSentAtIfMissing(tx.id, sentAt)
            scheduleConfirmationTimeout(tx.id, sentAt)
        }
        transactionRepository.getQueued().forEach { tx ->
            queue.send(
                RechargeRequest(
                    transactionId = tx.id,
                    customerName = tx.customerName,
                    payingNumber = tx.payingNumber,
                    rechargeNumber = tx.rechargeNumber,
                    amount = tx.amount,
                    plan = tx.plan,
                    ussdCode = tx.ussdCode
                )
            )
        }
    }

    override fun enqueue(request: RechargeRequest) {
        scope.launch {
            queue.send(request)
        }
    }

    internal fun close() {
        scope.cancel()
    }

    private suspend fun process(request: RechargeRequest) {
        if (!settings.masterSwitch.first()) {
            markFailed(request, "Automatic recharge is off. Review this payment before retrying.")
            return
        }
        // A preferred other phone sends even when this one has a usable Amtel SIM.
        if (!request.requireOverlay && remoteForwarder.prefersAnotherDevice() && tryForward(request)) return
        val subscriptionId = settings.amtelSubscriptionId.first()
        val simNotOnDevice = settings.amtelSimNotOnDevice.first()
        if (!AmtelSimReadiness.isReady(subscriptionId, simNotOnDevice)) {
            if (tryForward(request)) return
            val reason = AmtelSimReadiness.status(subscriptionId, simNotOnDevice)
            markFailed(request, "$reason. Select the correct Amtel SIM in Settings before recharging.")
            return
        }
        transactionRepository.updateStatus(request.transactionId, TransactionStatus.SENDING)

        val pin = settings.amtelPin.first()
        val delayMs = settings.ussdDelayMs.first().toLong()
        val overlayEnabled = settings.overlayEnabled.first() || request.requireOverlay
        val ussdCode = UssdFormatter.buildUssd(
            request.plan,
            request.rechargeNumber,
            request.amount,
            pin
        )
        val displayUssdCode = UssdFormatter.maskForDisplay(
            request.plan,
            request.rechargeNumber,
            request.amount,
            ussdCode
        )
        transactionRepository.updateUssdCode(request.transactionId, displayUssdCode)

        if (overlayEnabled && overlayController.awaitCancel(request, displayUssdCode, OVERLAY_COUNTDOWN_MS)) {
            transactionRepository.updateStatus(
                request.transactionId,
                TransactionStatus.DISMISSED,
                "Cancelled via overlay"
            )
            delay(delayMs)
            return
        }

        if (!settings.masterSwitch.first()) {
            markFailed(request, "Automatic recharge was turned off before dispatch.")
            return
        }
        val currentSubscriptionId = settings.amtelSubscriptionId.first()
        val currentSimNotOnDevice = settings.amtelSimNotOnDevice.first()
        if (!AmtelSimReadiness.isReady(currentSubscriptionId, currentSimNotOnDevice)) {
            if (tryForward(request)) return
            val reason = AmtelSimReadiness.status(currentSubscriptionId, currentSimNotOnDevice)
            markFailed(request, "$reason. Select the correct Amtel SIM in Settings before recharging.")
            return
        }

        val result = dispatcher.dispatch(
            ussdCode = ussdCode,
            subscriptionId = currentSubscriptionId,
            silent = pin.isNotBlank()
        )

        if (result.isSuccess) {
            val sentAt = System.currentTimeMillis()
            transactionRepository.markSent(request.transactionId, sentAt)
            scheduleConfirmationTimeout(request.transactionId, sentAt)
        } else {
            markFailed(request, result.exceptionOrNull()?.message ?: "Unknown error")
        }

        delay(delayMs)
    }

    /**
     * When this phone cannot send USSD, hand the stored transaction to another Amtel-ready
     * phone. Only local-origin payments are forwarded, so a remote request can never bounce
     * between phones. Returns false when no handoff happened and the normal failure applies.
     */
    private suspend fun tryForward(request: RechargeRequest): Boolean {
        if (request.requireOverlay) return false
        val transaction = transactionRepository.getById(request.transactionId) ?: return false
        // Persist the retryable state first: the target phone only executes failed or
        // review rows, and it may pull this transaction before the request reaches it.
        transactionRepository.updateStatus(
            request.transactionId,
            TransactionStatus.FAILED,
            "Amtel SIM unavailable. Trying another phone."
        )
        val updated = transactionRepository.getById(request.transactionId) ?: return false
        if (!remoteForwarder.forward(updated)) return false
        transactionRepository.updateStatus(
            request.transactionId,
            TransactionStatus.FAILED,
            "Sent to another phone for recharge."
        )
        notificationHelper.showAlert(
            "Recharge forwarded",
            "${request.customerName}: another phone will send this recharge."
        )
        return true
    }

    private suspend fun markFailed(request: RechargeRequest, message: String) {
        transactionRepository.updateStatus(request.transactionId, TransactionStatus.FAILED, message)
        notificationHelper.showAlert(
            "Recharge failed",
            "${request.customerName}: $message"
        )
    }

    private fun scheduleConfirmationTimeout(transactionId: Long, sentAt: Long) {
        scope.launch {
            val remainingMs = (sentAt + CONFIRMATION_TIMEOUT_MS - System.currentTimeMillis())
                .coerceAtLeast(0)
            delay(remainingMs)
            transactionRepository.failIfAwaitingConfirmationTimedOut(transactionId, sentAt)
        }
    }

    private companion object {
        const val CONFIRMATION_TIMEOUT_MS = 60_000L
        const val OVERLAY_COUNTDOWN_MS = 10_000L
    }
}

private object NoopRemoteRechargeForwarder : RemoteRechargeForwarder {
    override suspend fun prefersAnotherDevice(): Boolean = false
    override suspend fun forward(transaction: TransactionEntity): Boolean = false
}
