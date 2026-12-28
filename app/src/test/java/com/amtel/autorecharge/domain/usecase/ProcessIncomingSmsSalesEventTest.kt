package com.amtel.autorecharge.domain.usecase

import com.amtel.autorecharge.domain.model.ParsedSms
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

/** Sales today must include sales confirmations, not top-ups of our own Amtel balance. */
class ProcessIncomingSmsSalesEventTest {

    private val registry = SmsParserRegistry(listOf(AmtelConfirmParser()))

    private fun useCase(
        sales: FakeAmtelSalesEventRepository,
        settings: FakeRechargeSettings = FakeRechargeSettings(),
        external: FakeExternalRechargeRepository = FakeExternalRechargeRepository()
    ) = ProcessIncomingSmsUseCase(
        database = FakeIncomingSmsDatabaseOps(),
        customerRepository = FakeCustomerRepository(null),
        transactionRepository = FakeTransactionRepository(),
        externalRechargeRepository = external,
        amtelSalesEventRepository = sales,
        unknownPaymentRepository = FakeUnknownPaymentRepository(),
        ignoredNumberRepository = FakeIgnoredNumberRepository(),
        bundleRepository = FakeBundleRepository(),
        settings = settings,
        ussdQueueManager = FakeRechargeQueue(),
        notificationHelper = FakeSmsNotifier(),
        walletBalanceRepository = FakeWalletBalanceRepository(),
        debtRepository = com.amtel.autorecharge.testing.FakeDebtRepository()
    )

    private fun parse(body: String): ParsedSms.AmtelConfirmation =
        registry.parseByProvider("AMTEL_CONFIRM", "913", body) as ParsedSms.AmtelConfirmation

    private val topUpBody = "You received Airtime from 252710000040 - mfsuser on 22/12/2026 17:36:44, " +
        "TransactionID is 04373600000030830016; Amount is \$+10.00. " +
        "And you received commission \$+0.00. Now your balance is \$+10.25."

    private val saleNotificationBody = "You received Airtime from 252710000040 - mfsuser on 15/12/2026 09:59:52, " +
        "TransactionID is 04366700000030524827; Amount is \$+5.00"

    private val normalSaleBody = "04363400000030417874 confirmed. You sell \$+0.50 of airtime to 716736063 " +
        "on 12-12-2026 at 16:54:55 New EVC balance is \$+11.35."

    @Test
    fun `top-up notice updates EVC balance but does not add to Sales today`() = runTest {
        val sales = FakeAmtelSalesEventRepository()
        val settings = FakeRechargeSettings()
        val external = FakeExternalRechargeRepository()

        useCase(sales, settings, external)(parse(topUpBody))

        assertEquals(10.25, settings.latestEvcBalance ?: 0.0, 0.001)
        assertTrue(sales.recorded.isEmpty())
        assertTrue(external.recorded.isEmpty())
    }

    @Test
    fun `balance-less airtime sale notification still counts as a sale`() = runTest {
        val sales = FakeAmtelSalesEventRepository()

        useCase(sales)(parse(saleNotificationBody))

        assertEquals(1, sales.recorded.size)
        assertEquals("04366700000030524827", sales.recorded.single().eventRef)
        assertEquals(5.0, sales.recorded.single().amount, 0.001)
    }

    @Test
    fun `normal 913 sale confirmation still counts as a sale`() = runTest {
        val sales = FakeAmtelSalesEventRepository()

        useCase(sales)(parse(normalSaleBody))

        assertEquals(1, sales.recorded.size)
        assertEquals(0.50, sales.recorded.single().amount, 0.001)
    }
}
