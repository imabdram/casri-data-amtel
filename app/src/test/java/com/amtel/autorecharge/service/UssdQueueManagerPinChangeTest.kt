package com.amtel.autorecharge.service

import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.RechargeRequest
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.domain.usecase.RechargeSettings
import com.amtel.autorecharge.domain.usecase.RemoteRechargeForwarder
import com.amtel.autorecharge.domain.usecase.SmsNotifier
import com.amtel.autorecharge.domain.usecase.UssdDispatcher
import com.amtel.autorecharge.testing.FakeDispatch
import com.amtel.autorecharge.testing.FakeRechargeOverlayController
import com.amtel.autorecharge.testing.FakeSmsNotifier
import com.amtel.autorecharge.testing.FakeTransactionRepository
import com.amtel.autorecharge.testing.allFieldValues
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UssdQueueManagerPinChangeTest {

    @Test
    fun `dispatch uses current pin while stored code stays masked`() = runTest {
        val oldPin = "1357"
        val currentPin = "8642"
        val staleMaskedCode = "*918*717277574*2*5*PIN#"
        val dispatcher = GatedDispatcher()
        val notifier: SmsNotifier = FakeSmsNotifier()
        val settings = GatedRechargeSettings(initialPin = oldPin)
        val repository = FakeTransactionRepository().apply {
            inserted += TransactionEntity(
                id = 42L,
                uniqueKey = "MANUAL-TEST-42",
                provider = "MANUAL",
                customerName = "Test Customer",
                payingNumber = "0711111111",
                rechargeNumber = "717277574",
                amount = 2.5,
                plan = PlanType.BULAAL,
                ussdCode = staleMaskedCode,
                status = TransactionStatus.QUEUED,
                rawSms = ""
            )
        }
        val testDispatcher = UnconfinedTestDispatcher(testScheduler)
        val manager = UssdQueueManager(
            transactionRepository = repository,
            settings = settings,
            notificationHelper = notifier,
            dispatcher = dispatcher,
            overlayController = FakeRechargeOverlayController(),
            scope = CoroutineScope(SupervisorJob() + testDispatcher)
        )

        manager.enqueue(
            RechargeRequest(
                transactionId = 42L,
                customerName = "Test Customer",
                payingNumber = "0711111111",
                rechargeNumber = "717277574",
                amount = 2.5,
                plan = PlanType.BULAAL,
                ussdCode = staleMaskedCode
            )
        )

        settings.awaitPinRead()
        settings.setPin(currentPin)
        settings.releasePinRead()

        val dispatched = dispatcher.firstCall.await()
        advanceUntilIdle()

        assertEquals("*918*717277574*2*5*$currentPin#", dispatched.ussdCode)
        assertTrue(dispatched.silent)
        assertFalse(dispatched.ussdCode.contains(oldPin))
        assertFalse(dispatched.ussdCode == staleMaskedCode)

        val storedDisplayCode = repository.ussdUpdates.single().second
        assertEquals("*918*717277574*2*5*PIN#", storedDisplayCode)
        assertFalse(storedDisplayCode.contains(currentPin))
        assertFalse(storedDisplayCode.contains(oldPin))

        val storedTransaction = repository.inserted.single { it.id == 42L }
        assertEquals(storedDisplayCode, storedTransaction.ussdCode)
        assertFalse(storedTransaction.allFieldValues().contains(currentPin))
        assertFalse(storedTransaction.allFieldValues().contains(oldPin))
        assertEquals(42L, repository.markedSent.single().first)
        manager.close()
    }

    @Test
    fun `preferred other phone forwards before local dispatch`() = runTest {
        val dispatcher = GatedDispatcher()
        val repository = FakeTransactionRepository().apply {
            inserted += TransactionEntity(
                id = 7L,
                uniqueKey = "MANUAL-TEST-7",
                provider = "MANUAL",
                customerName = "Test Customer",
                payingNumber = "0711111111",
                rechargeNumber = "717277574",
                amount = 2.5,
                plan = PlanType.BULAAL,
                ussdCode = "*918*717277574*2*5*PIN#",
                status = TransactionStatus.QUEUED,
                rawSms = ""
            )
        }
        val settings = GatedRechargeSettings(initialPin = "1357").apply {
            preferredRechargeDeviceId.value = "other-device"
        }
        val forwarder = RecordingForwarder()
        val manager = UssdQueueManager(
            transactionRepository = repository,
            settings = settings,
            notificationHelper = FakeSmsNotifier(),
            dispatcher = dispatcher,
            overlayController = FakeRechargeOverlayController(),
            scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler)),
            remoteForwarder = forwarder
        )

        manager.enqueue(
            RechargeRequest(
                transactionId = 7L,
                customerName = "Test Customer",
                payingNumber = "0711111111",
                rechargeNumber = "717277574",
                amount = 2.5,
                plan = PlanType.BULAAL,
                ussdCode = "*918*717277574*2*5*PIN#"
            )
        )
        advanceUntilIdle()

        assertEquals(1, forwarder.forwarded)
        assertTrue(dispatcher.calls.isEmpty())
        manager.close()
    }

    private class RecordingForwarder : RemoteRechargeForwarder {
        var forwarded = 0
        override suspend fun prefersAnotherDevice(): Boolean = true
        override suspend fun forward(transaction: TransactionEntity): Boolean {
            forwarded++
            return true
        }
    }

    private class GatedDispatcher : UssdDispatcher {
        val calls = mutableListOf<FakeDispatch>()
        val firstCall = CompletableDeferred<FakeDispatch>()

        override suspend fun dispatch(
            ussdCode: String,
            subscriptionId: Int,
            silent: Boolean
        ): Result<Unit> {
            val call = FakeDispatch(ussdCode, subscriptionId, silent)
            calls += call
            firstCall.complete(call)
            return Result.success(Unit)
        }
    }

    private class GatedRechargeSettings(initialPin: String) : RechargeSettings {
        override val masterSwitch = MutableStateFlow(true)
        override val amtelSubscriptionId = MutableStateFlow(1)
        override val amtelSimNotOnDevice = MutableStateFlow(false)
        override val ussdDelayMs = MutableStateFlow(0)
        override val overlayEnabled = MutableStateFlow(false)
        override val preferredRechargeDeviceId = MutableStateFlow("")
        override val externalReviewWindowMs = MutableStateFlow(30 * 60 * 1000)

        private val pinState = MutableStateFlow(initialPin)
        private val pinGate = CompletableDeferred<Unit>()
        private val pinReadStarted = CompletableDeferred<Unit>()

        override val amtelPin: Flow<String> = flow {
            pinReadStarted.complete(Unit)
            pinGate.await()
            emit(pinState.value)
        }

        override suspend fun setLatestEvcBalance(balance: Double) = Unit

        suspend fun awaitPinRead() {
            pinReadStarted.await()
        }

        fun setPin(value: String) {
            pinState.value = value
        }

        fun releasePinRead() {
            pinGate.complete(Unit)
        }
    }
}
