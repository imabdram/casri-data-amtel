package com.amtel.autorecharge.service

import android.util.Log
import com.amtel.autorecharge.data.local.AmtelSimReadiness
import com.amtel.autorecharge.domain.model.RechargeRequest
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.domain.model.UssdDispatchException
import com.amtel.autorecharge.domain.repository.TransactionRepository
import com.amtel.autorecharge.domain.usecase.CallStateMonitor
import com.amtel.autorecharge.domain.usecase.RechargeOverlayController
import com.amtel.autorecharge.domain.usecase.RechargeQueue
import com.amtel.autorecharge.domain.usecase.RechargeSettings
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
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UssdQueueManager internal constructor(
    private val transactionRepository: TransactionRepository,
    private val settings: RechargeSettings,
    private val notificationHelper: SmsNotifier,
    private val dispatcher: UssdDispatcher,
    private val overlayController: RechargeOverlayController,
    private val callStateMonitor: CallStateMonitor,
    private val scope: CoroutineScope
) : RechargeQueue {

    @Inject
    constructor(
        transactionRepository: TransactionRepository,
        settings: RechargeSettings,
        notificationHelper: SmsNotifier,
        dispatcher: UssdDispatcher,
        overlayController: RechargeOverlayController,
        callStateMonitor: CallStateMonitor
    ) : this(
        transactionRepository,
        settings,
        notificationHelper,
        dispatcher,
        overlayController,
        callStateMonitor,
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
    )

    private val queue = Channel<RechargeRequest>(Channel.UNLIMITED)
    private val inFlightIds = ConcurrentHashMap.newKeySet<Long>()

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
                } finally {
                    inFlightIds.remove(request.transactionId)
                }
            }
        }
    }

    /** Recover safe queued work and fail requests whose dispatch outcome is uncertain. */
    private suspend fun recoverQueue() {
        transactionRepository.getSending().forEach { tx ->
            markUncertain(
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
            if (!inFlightIds.add(tx.id)) return@forEach
            try {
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
            } catch (error: Throwable) {
                inFlightIds.remove(tx.id)
                throw error
            }
        }
    }

    override fun enqueue(request: RechargeRequest) {
        if (!inFlightIds.add(request.transactionId)) return
        scope.launch {
            try {
                queue.send(request)
            } catch (error: Throwable) {
                inFlightIds.remove(request.transactionId)
                throw error
            }
        }
    }

    internal fun close() {
        scope.cancel()
    }

    private suspend fun process(request: RechargeRequest) {
        val current = transactionRepository.getById(request.transactionId) ?: return
        if (current.status != TransactionStatus.QUEUED) return
        if (!settings.masterSwitch.first()) {
            markFailed(request, "Automatic recharge is off. Review this payment before retrying.")
            return
        }
        // A preferred other phone sends even when this one has a usable Amtel SIM.
        val subscriptionId = settings.amtelSubscriptionId.first()
        val simNotOnDevice = settings.amtelSimNotOnDevice.first()
        if (!AmtelSimReadiness.isReady(subscriptionId, simNotOnDevice)) {
            val reason = AmtelSimReadiness.status(subscriptionId, simNotOnDevice)
            markFailed(request, "$reason. Select the correct Amtel SIM in Settings before recharging.")
            return
        }
        if (!callStateMonitor.awaitIdle(CALL_IDLE_TIMEOUT_MS)) {
            markFailed(request, CALL_IN_PROGRESS_MESSAGE)
            return
        }
        if (!transactionRepository.markSendingIfQueued(request.transactionId)) return

        val pin = settings.amtelPin.first()
        val delayMs = settings.ussdDelayMs.first().toLong()
        val overlayEnabled = settings.overlayEnabled.first()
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

        val overlayCountdownMs = settings.overlayCountdownSeconds.first() * 1000L
        if (overlayEnabled && overlayCountdownMs > 0 &&
            overlayController.awaitCancel(request, displayUssdCode, overlayCountdownMs)
        ) {
            transactionRepository.updateStatusIfInFlight(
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
            val reason = AmtelSimReadiness.status(currentSubscriptionId, currentSimNotOnDevice)
            markFailed(request, "$reason. Select the correct Amtel SIM in Settings before recharging.")
            return
        }
        // A call may have started during the overlay countdown; never send USSD into it.
        if (!callStateMonitor.awaitIdle(CALL_IDLE_TIMEOUT_MS)) {
            markFailed(request, CALL_IN_PROGRESS_MESSAGE)
            return
        }
        // A confirmation SMS (or dismiss) may have arrived during the overlay countdown or call wait.
        if (transactionRepository.getById(request.transactionId)?.status != TransactionStatus.SENDING) {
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
            val error = result.exceptionOrNull()
            val message = error?.message ?: "Unknown error"
            if (error is UssdDispatchException.Uncertain) {
                markUncertain(request, message)
            } else {
                markFailed(request, message)
            }
        }

        delay(delayMs)
    }

    private suspend fun markFailed(request: RechargeRequest, message: String) {
        if (!transactionRepository.updateStatusIfInFlight(
                request.transactionId,
                TransactionStatus.FAILED,
                message
            )
        ) return
        notificationHelper.showAlert(
            "Recharge failed",
            "${request.customerName}: $message"
        )
    }

    /**
     * USSD may have reached the network, so the money may already have moved. Retrying without
     * checking would risk a double recharge, so the row waits in a non-retryable state.
     */
    private suspend fun markUncertain(request: RechargeRequest, message: String) {
        if (!transactionRepository.updateStatusIfInFlight(
                request.transactionId,
                TransactionStatus.UNCERTAIN,
                message
            )
        ) return
        notificationHelper.showAlert(
            "Check the Amtel balance",
            "${request.customerName}: $message"
        )
    }

    private fun scheduleConfirmationTimeout(transactionId: Long, sentAt: Long) {
        scope.launch {
            val remainingMs = (sentAt + CONFIRMATION_TIMEOUT_MS - System.currentTimeMillis())
                .coerceAtLeast(0)
            delay(remainingMs)
            transactionRepository.markUncertainIfAwaitingConfirmationTimedOut(transactionId, sentAt)
        }
    }

    private companion object {
        const val CONFIRMATION_TIMEOUT_MS = 60_000L
        const val CALL_IDLE_TIMEOUT_MS = 60_000L
        const val CALL_IN_PROGRESS_MESSAGE =
            "A call is in progress. Recharge not sent; try again after the call."
    }
}
