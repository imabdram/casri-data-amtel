package com.amtel.autorecharge.service

import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.RechargeRequest
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.domain.model.UssdDispatchException
import com.amtel.autorecharge.domain.usecase.RechargeOverlayController
import com.amtel.autorecharge.domain.usecase.UssdDialogConfirmer
import com.amtel.autorecharge.domain.usecase.UssdDispatcher
import com.amtel.autorecharge.testing.FakeCallStateMonitor
import com.amtel.autorecharge.testing.FakeRechargeOverlayController
import com.amtel.autorecharge.testing.FakeRechargeSettings
import com.amtel.autorecharge.testing.FakeSmsNotifier
import com.amtel.autorecharge.testing.FakeTransactionRepository
import com.amtel.autorecharge.testing.FakeUssdDialogConfirmer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UssdQueueManagerOutcomeTest {

    @Test
    fun `interrupted dispatch becomes uncertain and is not retryable`() = runTest {
        val repository = repositoryWith(1L)
        val notifier = FakeSmsNotifier()
        val dispatcher = ResultDispatcher(
            Result.failure(
                UssdDispatchException.Uncertain(
                    "A call interrupted this USSD session. Check the Amtel balance before retrying."
                )
            )
        )
        val manager = manager(repository, notifier, dispatcher, FakeCallStateMonitor())

        manager.enqueue(request(1L))
        advanceUntilIdle()

        assertEquals(TransactionStatus.UNCERTAIN, repository.statusUpdates.last().second)
        assertTrue(repository.statusUpdates.last().third!!.contains("call"))
        assertEquals("Check the Amtel balance", notifier.alerts.last().first)
        manager.close()
    }

    @Test
    fun `definitely failed dispatch stays failed`() = runTest {
        val repository = repositoryWith(2L)
        val notifier = FakeSmsNotifier()
        val dispatcher = ResultDispatcher(
            Result.failure(UssdDispatchException.NotSent("USSD was rejected"))
        )
        val manager = manager(repository, notifier, dispatcher, FakeCallStateMonitor())

        manager.enqueue(request(2L))
        advanceUntilIdle()

        assertEquals(TransactionStatus.FAILED, repository.statusUpdates.last().second)
        assertEquals("Recharge failed", notifier.alerts.last().first)
        manager.close()
    }

    @Test
    fun `active call before dispatch pauses until call ends then sends without failing`() = runTest {
        val repository = repositoryWith(3L)
        val notifier = FakeSmsNotifier()
        val dispatcher = ResultDispatcher(Result.success(Unit))
        lateinit var callMonitor: FakeCallStateMonitor
        callMonitor = FakeCallStateMonitor(callActive = true) {
            if (callMonitor.idleChecks >= 2) callMonitor.callActive = false
        }
        val manager = manager(repository, notifier, dispatcher, callMonitor)

        manager.enqueue(request(3L))
        advanceUntilIdle()

        assertTrue(callMonitor.idleChecks >= 3)
        assertEquals(1, dispatcher.calls)
        assertEquals(TransactionStatus.SENT, repository.inserted.single().status)
        assertTrue(repository.statusUpdates.none { it.second == TransactionStatus.FAILED })
        assertTrue(notifier.alerts.isEmpty())
        manager.close()
    }

    @Test
    fun `call interrupting mid-dispatch marks check balance without retrying when auto-retry is off`() = runTest {
        val repository = repositoryWith(100L)
        val notifier = FakeSmsNotifier()
        val callMonitor = FakeCallStateMonitor(callActive = false)
        val settings = FakeRechargeSettings().apply { autoRetryAfterCallInterrupt.value = false }
        val dispatcher = ResultDispatcher(
            Result.failure(
                UssdDispatchException.CallInterrupted(
                    "A call interrupted this USSD session. Check the Amtel balance before retrying.",
                    maybeSent = true
                )
            )
        )
        val manager = manager(repository, notifier, dispatcher, callMonitor, settings = settings)

        manager.enqueue(request(100L))
        advanceUntilIdle()

        assertEquals(1, dispatcher.calls)
        assertEquals(TransactionStatus.UNCERTAIN, repository.statusUpdates.last().second)
        assertEquals("Check the Amtel balance", notifier.alerts.single().first)
        manager.close()
    }

    @Test
    fun `call interrupting mid-dispatch pauses and retries once after call ends`() = runTest {
        val repository = repositoryWith(10L)
        val notifier = FakeSmsNotifier()
        val settings = FakeRechargeSettings().apply { autoRetryAfterCallInterrupt.value = true }
        lateinit var callMonitor: FakeCallStateMonitor
        callMonitor = FakeCallStateMonitor(callActive = false) {
            if (callMonitor.idleChecks >= 3) callMonitor.callActive = false
        }
        var calls = 0
        val dispatcher = object : UssdDispatcher {
            override suspend fun dispatch(
                ussdCode: String,
                subscriptionId: Int,
                silent: Boolean
            ): Result<Unit> {
                calls++
                return if (calls == 1) {
                    callMonitor.callActive = true
                    Result.failure(
                        UssdDispatchException.CallInterrupted(
                            "A call interrupted this USSD session.",
                            maybeSent = true
                        )
                    )
                } else {
                    Result.success(Unit)
                }
            }
        }
        val manager = manager(repository, notifier, dispatcher, callMonitor, settings = settings)

        manager.enqueue(request(10L))
        advanceUntilIdle()

        assertEquals(2, calls)
        assertEquals(TransactionStatus.SENT, repository.inserted.single().status)
        assertTrue(
            repository.statusUpdates.none {
                it.second == TransactionStatus.FAILED || it.second == TransactionStatus.UNCERTAIN
            }
        )
        assertTrue(notifier.alerts.isEmpty())
        manager.close()
    }

    @Test
    fun `call interrupting mid-dispatch only fails when retry after call ends fails`() = runTest {
        val repository = repositoryWith(11L)
        val notifier = FakeSmsNotifier()
        val settings = FakeRechargeSettings().apply { autoRetryAfterCallInterrupt.value = true }
        val callMonitor = FakeCallStateMonitor(callActive = false)
        var calls = 0
        val dispatcher = object : UssdDispatcher {
            override suspend fun dispatch(
                ussdCode: String,
                subscriptionId: Int,
                silent: Boolean
            ): Result<Unit> {
                calls++
                return if (calls == 1) {
                    Result.failure(
                        UssdDispatchException.CallInterrupted(
                            "A call interrupted this USSD session.",
                            maybeSent = true
                        )
                    )
                } else {
                    Result.failure(UssdDispatchException.NotSent("USSD was rejected"))
                }
            }
        }
        val manager = manager(repository, notifier, dispatcher, callMonitor, settings = settings)

        manager.enqueue(request(11L))
        advanceUntilIdle()

        assertEquals(2, calls)
        assertEquals(TransactionStatus.FAILED, repository.statusUpdates.last().second)
        assertEquals("Recharge failed", notifier.alerts.single().first)
        manager.close()
    }

    @Test
    fun `confirmation SMS during post-call pause skips retry and keeps confirmed status`() = runTest {
        val repository = repositoryWith(12L)
        val notifier = FakeSmsNotifier()
        val settings = FakeRechargeSettings().apply { autoRetryAfterCallInterrupt.value = true }
        lateinit var callMonitor: FakeCallStateMonitor
        callMonitor = FakeCallStateMonitor(callActive = false) {
            if (callMonitor.callActive) {
                repository.confirm(12L, "REF-12")
                callMonitor.callActive = false
            }
        }
        var calls = 0
        val dispatcher = object : UssdDispatcher {
            override suspend fun dispatch(
                ussdCode: String,
                subscriptionId: Int,
                silent: Boolean
            ): Result<Unit> {
                calls++
                callMonitor.callActive = true
                return Result.failure(
                    UssdDispatchException.CallInterrupted(
                        "A call interrupted this USSD session.",
                        maybeSent = true
                    )
                )
            }
        }
        val manager = manager(repository, notifier, dispatcher, callMonitor, settings = settings)

        manager.enqueue(request(12L))
        advanceUntilIdle()

        assertEquals(1, calls)
        assertEquals(TransactionStatus.CONFIRMED, repository.inserted.single().status)
        assertTrue(notifier.alerts.isEmpty())
        manager.close()
    }

    @Test
    fun `pre-send call interruption does not consume post-call retry`() = runTest {
        val repository = repositoryWith(13L)
        val notifier = FakeSmsNotifier()
        val settings = FakeRechargeSettings().apply { autoRetryAfterCallInterrupt.value = true }
        val callMonitor = FakeCallStateMonitor(callActive = false)
        var calls = 0
        val dispatcher = object : UssdDispatcher {
            override suspend fun dispatch(
                ussdCode: String,
                subscriptionId: Int,
                silent: Boolean
            ): Result<Unit> {
                calls++
                return when (calls) {
                    1 -> Result.failure(
                        UssdDispatchException.CallInterrupted("Call started before send", maybeSent = false)
                    )
                    2 -> Result.failure(
                        UssdDispatchException.CallInterrupted("Call interrupted send", maybeSent = true)
                    )
                    else -> Result.success(Unit)
                }
            }
        }
        val manager = manager(repository, notifier, dispatcher, callMonitor, settings = settings)

        manager.enqueue(request(13L))
        advanceUntilIdle()

        assertEquals(3, calls)
        assertEquals(TransactionStatus.SENT, repository.inserted.single().status)
        assertTrue(notifier.alerts.isEmpty())
        manager.close()
    }

    @Test
    fun `second mid-dispatch call interruption becomes uncertain instead of looping`() = runTest {
        val repository = repositoryWith(14L)
        val notifier = FakeSmsNotifier()
        val settings = FakeRechargeSettings().apply { autoRetryAfterCallInterrupt.value = true }
        val callMonitor = FakeCallStateMonitor(callActive = false)
        val dispatcher = ResultDispatcher(
            Result.failure(
                UssdDispatchException.CallInterrupted(
                    "A call interrupted this USSD session.",
                    maybeSent = true
                )
            )
        )
        val manager = manager(repository, notifier, dispatcher, callMonitor, settings = settings)

        manager.enqueue(request(14L))
        advanceUntilIdle()

        assertEquals(2, dispatcher.calls)
        assertEquals(TransactionStatus.UNCERTAIN, repository.statusUpdates.last().second)
        assertEquals("Check the Amtel balance", notifier.alerts.single().first)
        manager.close()
    }

    @Test
    fun `already confirmed transaction is skipped before dispatch`() = runTest {
        val repository = repositoryWith(4L, status = TransactionStatus.CONFIRMED)
        val notifier = FakeSmsNotifier()
        val dispatcher = ResultDispatcher(Result.success(Unit))
        val manager = manager(repository, notifier, dispatcher, FakeCallStateMonitor())

        manager.enqueue(request(4L))
        advanceUntilIdle()

        assertEquals(0, dispatcher.calls)
        assertEquals(TransactionStatus.CONFIRMED, repository.inserted.single().status)
        assertTrue(notifier.alerts.isEmpty())
        manager.close()
    }

    @Test
    fun `confirmation during overlay countdown aborts dispatch and preserves confirmed status`() = runTest {
        val repository = repositoryWith(5L)
        val notifier = FakeSmsNotifier()
        val dispatcher = ResultDispatcher(Result.success(Unit))
        val settings = FakeRechargeSettings().apply { overlayEnabled.value = true }
        val overlay = object : RechargeOverlayController {
            override suspend fun awaitCancel(
                request: RechargeRequest,
                displayUssdCode: String,
                timeoutMs: Long
            ): Boolean {
                repository.confirm(request.transactionId, "REF-1")
                return false
            }
        }
        val manager = manager(
            repository = repository,
            notifier = notifier,
            dispatcher = dispatcher,
            callStateMonitor = FakeCallStateMonitor(),
            settings = settings,
            overlayController = overlay
        )

        manager.enqueue(request(5L))
        advanceUntilIdle()

        assertEquals(0, dispatcher.calls)
        assertEquals(TransactionStatus.CONFIRMED, repository.inserted.single().status)
        assertTrue(repository.markedSent.isEmpty())
        manager.close()
    }

    @Test
    fun `late uncertain callback does not overwrite confirmed status or alert`() = runTest {
        val repository = repositoryWith(6L)
        val notifier = FakeSmsNotifier()
        val dispatcher = object : UssdDispatcher {
            var calls = 0

            override suspend fun dispatch(
                ussdCode: String,
                subscriptionId: Int,
                silent: Boolean
            ): Result<Unit> {
                calls++
                repository.confirm(6L, "REF-6")
                return Result.failure(
                    UssdDispatchException.Uncertain("A call interrupted this USSD session.")
                )
            }
        }
        val manager = manager(repository, notifier, dispatcher, FakeCallStateMonitor())

        manager.enqueue(request(6L))
        advanceUntilIdle()

        assertEquals(1, dispatcher.calls)
        assertEquals(TransactionStatus.CONFIRMED, repository.inserted.single().status)
        assertTrue(notifier.alerts.isEmpty())
        manager.close()
    }

    @Test
    fun `duplicate enqueue of the same transaction only dispatches once`() = runTest {
        val repository = repositoryWith(7L)
        val notifier = FakeSmsNotifier()
        val dispatcher = ResultDispatcher(Result.success(Unit))
        val manager = manager(repository, notifier, dispatcher, FakeCallStateMonitor())

        manager.enqueue(request(7L))
        manager.enqueue(request(7L))
        advanceUntilIdle()

        assertEquals(1, dispatcher.calls)
        assertEquals(TransactionStatus.SENT, repository.inserted.single().status)
        manager.close()
    }

    @Test
    fun `claimForRetry rejects confirmed and in-flight rows but accepts retryable statuses`() = runTest {
        val repository = repositoryWith(8L, status = TransactionStatus.CONFIRMED)
        assertFalse(repository.claimForRetry(8L))
        assertEquals(TransactionStatus.CONFIRMED, repository.getById(8L)?.status)

        repository.inserted[0] = repository.inserted[0].copy(status = TransactionStatus.QUEUED)
        assertFalse(repository.claimForRetry(8L))

        repository.inserted[0] = repository.inserted[0].copy(status = TransactionStatus.SENDING)
        assertFalse(repository.claimForRetry(8L))

        repository.inserted[0] = repository.inserted[0].copy(status = TransactionStatus.SENT)
        assertFalse(repository.claimForRetry(8L))

        repository.inserted[0] = repository.inserted[0].copy(status = TransactionStatus.UNCERTAIN)
        assertTrue(repository.claimForRetry(8L))
        assertEquals(TransactionStatus.QUEUED, repository.getById(8L)?.status)
    }

    @Test
    fun `late success callback does not overwrite confirmed status`() = runTest {
        val repository = repositoryWith(9L)
        val notifier = FakeSmsNotifier()
        val dispatcher = object : UssdDispatcher {
            var calls = 0

            override suspend fun dispatch(
                ussdCode: String,
                subscriptionId: Int,
                silent: Boolean
            ): Result<Unit> {
                calls++
                repository.confirm(9L, "REF-9")
                return Result.success(Unit)
            }
        }
        val manager = manager(repository, notifier, dispatcher, FakeCallStateMonitor())

        manager.enqueue(request(9L))
        advanceUntilIdle()

        assertEquals(1, dispatcher.calls)
        assertEquals(TransactionStatus.CONFIRMED, repository.inserted.single().status)
        assertTrue(repository.markedSent.isEmpty())
        manager.close()
    }

    private fun repositoryWith(
        id: Long,
        status: TransactionStatus = TransactionStatus.QUEUED
    ) = FakeTransactionRepository().apply {
        inserted += TransactionEntity(
            id = id,
            uniqueKey = "MANUAL-$id",
            provider = "MANUAL",
            customerName = "Test Customer",
            payingNumber = "0711111111",
            rechargeNumber = "717277574",
            amount = 2.5,
            plan = PlanType.BULAAL,
            ussdCode = "*918*717277574*2*5*PIN#",
            status = status,
            rawSms = ""
        )
    }

    private fun request(id: Long) = RechargeRequest(
        transactionId = id,
        customerName = "Test Customer",
        payingNumber = "0711111111",
        rechargeNumber = "717277574",
        amount = 2.5,
        plan = PlanType.BULAAL,
        ussdCode = "*918*717277574*2*5*PIN#"
    )

    private fun kotlinx.coroutines.test.TestScope.manager(
        repository: FakeTransactionRepository,
        notifier: FakeSmsNotifier,
        dispatcher: UssdDispatcher,
        callStateMonitor: FakeCallStateMonitor,
        settings: FakeRechargeSettings = FakeRechargeSettings(),
        overlayController: RechargeOverlayController = FakeRechargeOverlayController(),
        dialogConfirmer: UssdDialogConfirmer = FakeUssdDialogConfirmer()
    ) = UssdQueueManager(
        transactionRepository = repository,
        settings = settings,
        notificationHelper = notifier,
        dispatcher = dispatcher,
        overlayController = overlayController,
        callStateMonitor = callStateMonitor,
        dialogConfirmer = dialogConfirmer,
        scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
    )

    private class ResultDispatcher(private val result: Result<Unit>) : UssdDispatcher {
        var calls = 0

        override suspend fun dispatch(
            ussdCode: String,
            subscriptionId: Int,
            silent: Boolean
        ): Result<Unit> {
            calls++
            return result
        }
    }
}
