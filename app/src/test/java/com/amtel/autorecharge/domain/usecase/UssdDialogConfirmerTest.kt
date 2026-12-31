package com.amtel.autorecharge.domain.usecase

import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.domain.repository.TransactionRepository
import com.amtel.autorecharge.testing.FakeCallStateMonitor
import com.amtel.autorecharge.testing.FakeSmsNotifier
import com.amtel.autorecharge.testing.FakeTransactionRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UssdDialogConfirmerTest {

    private fun transaction(status: TransactionStatus = TransactionStatus.SENT) = TransactionEntity(
        id = 7L,
        uniqueKey = "MANUAL-7",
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

    private fun confirmer(
        repository: FakeTransactionRepository,
        notifier: FakeSmsNotifier = FakeSmsNotifier(),
        callMonitor: FakeCallStateMonitor = FakeCallStateMonitor(),
        available: Boolean = true
    ) = DefaultUssdDialogConfirmer(
        transactionRepository = repository,
        callStateMonitor = callMonitor,
        notificationHelper = notifier,
        accessibilityState = object : UssdDialogAccessibilityState {
            override fun isServiceEnabled(): Boolean = available
        }
    )

    @Test
    fun `success dialog confirms armed transaction before SMS`() = runTest {
        val repository = FakeTransactionRepository().apply {
            inserted += transaction()
            dailyTransactionSummary = TransactionRepository.DailyTransactionSummary(4, 2)
        }
        val notifier = FakeSmsNotifier()
        val confirmer = confirmer(repository, notifier)
        confirmer.arm(7L)

        val handled = confirmer.handleDialogText(
            "You have successfully recharged 717277574 with \$2.50",
            "com.android.phone"
        )

        assertTrue(handled)
        assertEquals(TransactionStatus.CONFIRMED, repository.inserted.single().status)
        assertEquals("USSD_DIALOG", repository.inserted.single().amtelConfirmationRef)
        assertEquals(4 to 2, notifier.dailySummaries.single())
        assertFalse(confirmer.isArmed())
    }

    @Test
    fun `unclear dialog text does not confirm or close the dialog`() = runTest {
        val repository = FakeTransactionRepository().apply { inserted += transaction() }
        val confirmer = confirmer(repository)
        confirmer.arm(7L)

        val handled = confirmer.handleDialogText("Thank you", "com.android.phone")

        assertFalse(handled)
        assertEquals(TransactionStatus.SENT, repository.inserted.single().status)
        assertTrue(confirmer.isArmed())
    }

    @Test
    fun `failure dialog marks the armed transaction failed`() = runTest {
        val repository = FakeTransactionRepository().apply {
            inserted += transaction()
            dailyTransactionSummary = TransactionRepository.DailyTransactionSummary(4, 3)
        }
        val notifier = FakeSmsNotifier()
        val confirmer = confirmer(repository, notifier)
        confirmer.arm(7L)

        val handled = confirmer.handleDialogText("Request failed: invalid PIN", "com.android.phone")

        assertTrue(handled)
        assertEquals(TransactionStatus.FAILED, repository.inserted.single().status)
        assertEquals("Recharge failed", notifier.alerts.single().first)
        assertEquals(4 to 3, notifier.dailySummaries.single())
    }

    @Test
    fun `prompt dialog leaves the transaction uncertain and not confirmed`() = runTest {
        val repository = FakeTransactionRepository().apply { inserted += transaction() }
        val notifier = FakeSmsNotifier()
        val confirmer = confirmer(repository, notifier)
        confirmer.arm(7L)

        val handled = confirmer.handleDialogText(
            "Please enter the amount\n1. Buy bundle",
            "com.android.phone"
        )

        assertTrue(handled)
        assertEquals(TransactionStatus.UNCERTAIN, repository.inserted.single().status)
        assertEquals("Check the Amtel balance", notifier.alerts.single().first)
    }

    @Test
    fun `unarmed confirmer ignores dialogs`() = runTest {
        val repository = FakeTransactionRepository().apply { inserted += transaction() }
        val confirmer = confirmer(repository)

        val handled = confirmer.handleDialogText(
            "You have successfully recharged 717277574 with \$2.50",
            "com.android.phone"
        )

        assertFalse(handled)
        assertEquals(TransactionStatus.SENT, repository.inserted.single().status)
    }
}
