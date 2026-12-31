package com.amtel.autorecharge.domain.usecase

import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.domain.model.ParsedSms
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.domain.parser.AmtelConfirmParser
import com.amtel.autorecharge.domain.parser.SmsParserRegistry
import com.amtel.autorecharge.testing.FakeAmtelSalesEventRepository
import com.amtel.autorecharge.testing.FakeBundleRepository
import com.amtel.autorecharge.testing.FakeCustomerRepository
import com.amtel.autorecharge.testing.FakeExternalRechargeRepository
import com.amtel.autorecharge.testing.FakeIgnoredNumberRepository
import com.amtel.autorecharge.testing.FakeIncomingSmsDatabaseOps
import com.amtel.autorecharge.testing.FakeRechargeQueue
import com.amtel.autorecharge.testing.FakeRechargeSettings
import com.amtel.autorecharge.testing.FakeSmsNotifier
import com.amtel.autorecharge.testing.FakeTransactionRepository
import com.amtel.autorecharge.testing.FakeUnknownPaymentRepository
import com.amtel.autorecharge.testing.FakeWalletBalanceRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A late 913 SMS must attach to a dialog-confirmed recharge, not create an external duplicate. */
class ProcessIncomingSmsDialogReconciliationTest {

    private val registry = SmsParserRegistry(listOf(AmtelConfirmParser()))

    private fun parse(body: String): ParsedSms.AmtelConfirmation =
        registry.parseByProvider("AMTEL_CONFIRM", "913", body) as ParsedSms.AmtelConfirmation

    @Test
    fun `late 913 SMS replaces the dialog ref without an external recharge`() = runTest {
        val now = System.currentTimeMillis()
        val repository = FakeTransactionRepository().apply {
            inserted += TransactionEntity(
                id = 21L,
                uniqueKey = "MANUAL-21",
                provider = "MANUAL",
                customerName = "Test Customer",
                payingNumber = "0711111111",
                rechargeNumber = "716736063",
                amount = 0.50,
                plan = PlanType.BULAAL,
                ussdCode = "*918*716736063*05*PIN#",
                status = TransactionStatus.CONFIRMED,
                amtelConfirmationRef = "USSD_DIALOG",
                rawSms = "",
                timestamp = now - 5_000
            )
        }
        val external = FakeExternalRechargeRepository()
        val useCase = ProcessIncomingSmsUseCase(
            database = FakeIncomingSmsDatabaseOps(),
            customerRepository = FakeCustomerRepository(null),
            transactionRepository = repository,
            externalRechargeRepository = external,
            amtelSalesEventRepository = FakeAmtelSalesEventRepository(),
            unknownPaymentRepository = FakeUnknownPaymentRepository(),
            ignoredNumberRepository = FakeIgnoredNumberRepository(),
            bundleRepository = FakeBundleRepository(),
            settings = FakeRechargeSettings(),
            ussdQueueManager = FakeRechargeQueue(),
            notificationHelper = FakeSmsNotifier(),
            walletBalanceRepository = FakeWalletBalanceRepository(),
            debtRepository = com.amtel.autorecharge.testing.FakeDebtRepository()
        )

        useCase(
            parse(
                "04363400000030417874 confirmed. You sell \$+0.50 of airtime to 716736063 " +
                    "on 12-12-2026 at 16:54:55 New EVC balance is \$+11.35."
            )
        )

        assertTrue(external.recorded.isEmpty())
        assertEquals("04363400000030417874", repository.inserted.single().amtelConfirmationRef)
        assertEquals(TransactionStatus.CONFIRMED, repository.inserted.single().status)
    }
}
