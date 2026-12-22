package com.amtel.autorecharge.service

import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.RechargeRequest
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.domain.model.UssdDispatchException
import com.amtel.autorecharge.domain.usecase.UssdDispatcher
import com.amtel.autorecharge.testing.FakeCallStateMonitor
import com.amtel.autorecharge.testing.FakeRechargeOverlayController
import com.amtel.autorecharge.testing.FakeRechargeSettings
import com.amtel.autorecharge.testing.FakeSmsNotifier
import com.amtel.autorecharge.testing.FakeTransactionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
    fun `an active call blocks dispatch`() = runTest {
        val repository = repositoryWith(3L)
        val notifier = FakeSmsNotifier()
        val dispatcher = ResultDispatcher(Result.success(Unit))
        val manager = manager(repository, notifier, dispatcher, FakeCallStateMonitor(callActive = true))

        manager.enqueue(request(3L))
        advanceUntilIdle()

        assertEquals(0, dispatcher.calls)
        assertEquals(TransactionStatus.FAILED, repository.statusUpdates.last().second)
        assertTrue(repository.statusUpdates.last().third!!.contains("call"))
        manager.close()
    }

    private fun repositoryWith(id: Long) = FakeTransactionRepository().apply {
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
            status = TransactionStatus.QUEUED,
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
        callStateMonitor: FakeCallStateMonitor
    ) = UssdQueueManager(
        transactionRepository = repository,
        settings = FakeRechargeSettings(),
        notificationHelper = notifier,
        dispatcher = dispatcher,
        overlayController = FakeRechargeOverlayController(),
        callStateMonitor = callStateMonitor,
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
