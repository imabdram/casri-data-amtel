package com.amtel.autorecharge.domain.wallet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MycashWalletSmsParserTest {

    private val parser = MycashWalletSmsParser()
    private val registry = WalletParserRegistry(listOf(parser))

    private fun transaction(body: String): WalletTransaction =
        (parser.parse(body) as WalletSmsParseResult.Transaction).transaction

    @Test
    fun `incoming transfer carries amount counterparty phone balance and timestamp`() {
        val body = "-MYCASH- waxaad USD 1.50 ka heshay FARDOWSO CABDISHAKUUR MIRE " +
            "+252717961195 Tariikhda: On 12 Dec 2026 at 05:13PM Haraagaagu waa USD7.84."

        val result = transaction(body)

        assertEquals(WalletTransactionType.IN, result.type)
        assertEquals(1.50, result.amount, 0.001)
        assertEquals("FARDOWSO CABDISHAKUUR MIRE", result.counterparty)
        assertEquals("717961195", result.phone)
        assertEquals(7.84, result.reportedBalance ?: 0.0, 0.001)
        assertTrue(result.isVerified)
        assertNotNull(result.smsTimestamp)
        assertEquals(WalletSmsTime.parseSomaliDateTime(body), result.smsTimestamp)
    }

    @Test
    fun `merchant variant drops the ganacsade label and accepts colon balance`() {
        val body = "-MYCASH- USD 0.20 Ayaad ka heshay ganacsade DHADHAN IYO DHEEF " +
            "+252717999469 Tariikhda: On 14 Dec 2026 at 11:14AM Haraagaagu:waa USD7.34."

        val result = transaction(body)

        assertEquals(WalletTransactionType.IN, result.type)
        assertEquals(0.20, result.amount, 0.001)
        assertEquals("DHADHAN IYO DHEEF", result.counterparty)
        assertEquals(7.34, result.reportedBalance ?: 0.0, 0.001)
    }

    @Test
    fun `english received variant is parsed`() {
        val body = "-MYCASH- \$12.50 Received from John Doe +252717000000 " +
            "Tariikhda: On 15 Dec 2026 at 10:00AM Haraagaagu waa USD20.00."

        val result = transaction(body)

        assertEquals(WalletTransactionType.IN, result.type)
        assertEquals(12.50, result.amount, 0.001)
        assertEquals("John Doe", result.counterparty)
        assertEquals("717000000", result.phone)
        assertEquals(20.00, result.reportedBalance ?: 0.0, 0.001)
    }

    @Test
    fun `outgoing transfer is parsed as money leaving the wallet`() {
        val body = "-MYCASH- USD 75.00 ayaad uwareejisay Cabdishakuur Axmed Aadan " +
            "(+252717732796) Tariikhda: On 12 Dec 2026 at 07:26PM Haraagaagu waa USD10.84."

        val result = transaction(body)

        assertEquals(WalletTransactionType.OUT, result.type)
        assertEquals(75.00, result.amount, 0.001)
        assertEquals(-75.00, result.signedAmount, 0.001)
        assertEquals("Cabdishakuur Axmed Aadan", result.counterparty)
        assertEquals("717732796", result.phone)
        assertEquals(10.84, result.reportedBalance ?: 0.0, 0.001)
    }

    @Test
    fun `outgoing merchant transfer keeps merchant code and tell number`() {
        val body = "-MYCASH- USD 5.00 ayaad uwareejisay HORMUUD SHOP (918310), " +
            "Tell No: +252717732796 Tariikhda: On 12 Dec 2026 at 07:26PM Haraagaagu waa USD10.84."

        val result = transaction(body)

        assertEquals(WalletTransactionType.OUT, result.type)
        assertEquals("HORMUUD SHOP", result.counterparty)
        assertEquals("918310", result.merchantCode)
        assertEquals("717732796", result.phone)
    }

    @Test
    fun `deposit and withdrawal are recognized with their direction`() {
        val deposit = transaction(
            "-MYCASH- USD 20.00 ayaa dhigatay akoon kaaga. " +
                "Tariikhda: On 19 Dec 2026 at 08:41PM Haraagaagu waa USD30.00."
        )
        val withdrawal = transaction(
            "-MYCASH- USD 5.00 ayaa kala baxday akoon kaaga. " +
                "Tariikhda: On 19 Dec 2026 at 08:42PM Haraagagu waa USD25.00."
        )

        assertEquals(WalletTransactionType.DEPOSIT, deposit.type)
        assertEquals(20.0, deposit.signedAmount, 0.001)
        assertEquals(30.00, deposit.reportedBalance ?: 0.0, 0.001)

        assertEquals(WalletTransactionType.WITHDRAWAL, withdrawal.type)
        assertEquals(-5.0, withdrawal.signedAmount, 0.001)
        assertEquals(25.00, withdrawal.reportedBalance ?: 0.0, 0.001)
    }

    @Test
    fun `salary is parsed with company name`() {
        val body = "-MYCASH- Waxaad USD 100.00 Mushaar ka heshay CASRI DATA LTD " +
            "Tariikhda: On 19 Dec 2026 at 09:00AM Haraagaagu waa USD130.00."

        val result = transaction(body)

        assertEquals(WalletTransactionType.SALARY, result.type)
        assertEquals(100.00, result.amount, 0.001)
        assertEquals("CASRI DATA LTD", result.counterparty)
        assertEquals(130.00, result.reportedBalance ?: 0.0, 0.001)
    }

    @Test
    fun `top-up confirmation has no reported balance`() {
        val body = "B1RTOP261217.1256.C9KDmb Confirmed On 17 Dec 2026 at 12:56PM." +
            "You top-uped USD 5.00 to +252717102026. Service charge USD 0.00."

        val result = transaction(body)

        assertEquals(WalletTransactionType.TOPUP, result.type)
        assertEquals(5.00, result.amount, 0.001)
        assertEquals(-5.00, result.signedAmount, 0.001)
        assertEquals("717102026", result.phone)
        assertNull(result.reportedBalance)
        assertFalse(result.isVerified)
    }

    @Test
    fun `incoming message without a balance is still a transaction`() {
        val body = "-MYCASH- waxaad USD 2.00 ka heshay ALI HASSAN +252710000000 " +
            "Tariikhda: On 15 Dec 2026 at 10:00AM."

        val result = transaction(body)

        assertEquals(WalletTransactionType.IN, result.type)
        assertNull(result.reportedBalance)
        assertFalse(result.isVerified)
    }

    @Test
    fun `large amount and zero balance are preserved`() {
        val body = "-MYCASH- waxaad USD 999.99 ka heshay BIG SHOP +252717111111 " +
            "Tariikhda: On 19 Dec 2026 at 08:41PM Haraagaagu waa USD0.00."

        val result = transaction(body)

        assertEquals(999.99, result.amount, 0.001)
        assertEquals(0.0, result.reportedBalance ?: -1.0, 0.001)
    }

    @Test
    fun `hyphenated counterparty name is not truncated`() {
        val body = "-MYCASH- waxaad USD 85.00 ka heshay AMAL EXPRESS LAAS-ANOOD " +
            "+252633980111 Tariikhda: On 17 Dec 2026 at 08:14PM Haraagaagu waa USD85.48."

        val result = transaction(body)

        assertEquals("AMAL EXPRESS LAAS-ANOOD", result.counterparty)
    }

    @Test
    fun `otp verification and subscriber links are noise`() {
        assertEquals(
            WalletSmsParseResult.Noise,
            parser.parse("1234 is your OTP code. Do not share it.")
        )
        assertEquals(WalletSmsParseResult.Noise, parser.parse("Code is 5678"))
        assertEquals(
            WalletSmsParseResult.Noise,
            parser.parse("-MYCASH- subscriber/sms//subscriber_topup.html")
        )
        assertEquals(
            WalletSmsParseResult.Noise,
            parser.parse("-MYCASH- Welcome to MyCash")
        )
    }

    @Test
    fun `unrelated sender is not claimed by the registry`() {
        assertEquals(
            WalletSmsParseResult.NotMine,
            registry.parse("Your parcel is ready for pickup")
        )
    }
}
