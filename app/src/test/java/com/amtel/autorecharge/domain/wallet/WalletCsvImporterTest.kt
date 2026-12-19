package com.amtel.autorecharge.domain.wallet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WalletCsvImporterTest {

    private val importer = WalletCsvImporter()

    @Test
    fun `out-of-order rows are replayed in timestamp order`() {
        val csv = """
            timestamp,type,amount,balance
            2026-12-19T12:00:00+03:00,in,10.00,110.00
            2026-12-19T10:00:00+03:00,in,100.00,100.00
            2026-12-19T14:00:00+03:00,out,20.00,90.00
        """.trimIndent()

        val result = importer.import(csv)

        assertEquals(3, result.transactions.size)
        assertEquals(90.0, result.balance.current ?: 0.0, 0.001)
        assertEquals(90.0, result.balance.calculatedBalance, 0.001)
        assertEquals(0.0, result.balance.discrepancy, 0.001)
        assertFalse(result.balance.needsReview)
        assertEquals(listOf(100.0, 110.0, 90.0), result.transactions.map { it.reportedBalance })
    }

    @Test
    fun `top-up without a balance leaves current unchanged and flags the difference`() {
        val csv = """
            timestamp,type,amount,balance
            2026-12-19T10:00:00+03:00,in,100.00,100.00
            2026-12-19T11:00:00+03:00,topup,5.00,
        """.trimIndent()

        val result = importer.import(csv)

        assertEquals(100.0, result.balance.current ?: 0.0, 0.001)
        assertEquals(95.0, result.balance.calculatedBalance, 0.001)
        assertEquals(-5.0, result.balance.discrepancy, 0.001)
        assertTrue(result.balance.needsReview)
    }

    @Test
    fun `duplicate raw sms rows collapse into one transaction`() {
        val sms = "-MYCASH- waxaad USD 1.50 ka heshay FARDOWSO CABDISHAKUUR MIRE " +
            "+252717961195 Tariikhda: On 12 Dec 2026 at 05:13PM Haraagaagu waa USD7.84."
        val csv = """
            timestamp,raw_sms
            2026-12-19T10:00:00+03:00,"$sms"
            2026-12-19T10:00:00+03:00,"$sms"
        """.trimIndent()

        val result = importer.import(csv)

        assertEquals(1, result.transactions.size)
        assertEquals(1, result.duplicateRows)
        assertEquals(7.84, result.balance.current ?: 0.0, 0.001)
    }

    @Test
    fun `raw sms row uses the csv balance when the message has none`() {
        val sms = "B1RTOP261217.1256.C9KDmb Confirmed On 17 Dec 2026 at 12:56PM." +
            "You top-uped USD 5.00 to +252717102026. Service charge USD 0.00."
        val csv = """
            timestamp,balance,raw_sms
            2026-12-19T10:00:00+03:00,42.50,"$sms"
        """.trimIndent()

        val result = importer.import(csv)

        assertEquals(1, result.transactions.size)
        assertEquals(WalletTransactionType.TOPUP, result.transactions.single().type)
        assertEquals(42.50, result.transactions.single().reportedBalance ?: 0.0, 0.001)
        assertEquals(42.50, result.balance.current ?: 0.0, 0.001)
    }

    @Test
    fun `unusable rows are skipped with a reason`() {
        val csv = """
            timestamp,type,amount,balance
            2026-12-19T10:00:00+03:00,in,,
            2026-12-19T11:00:00+03:00,out,-5.00,
            2026-12-19T12:00:00+03:00,in,5.00,50.00
        """.trimIndent()

        val result = importer.import(csv)

        assertEquals(1, result.transactions.size)
        assertEquals(2, result.skippedRows.size)
        assertEquals(50.0, result.balance.current ?: 0.0, 0.001)
    }

    @Test
    fun `missing timestamp column is reported`() {
        val csv = """
            type,amount,balance
            in,5.00,50.00
        """.trimIndent()

        val result = importer.import(csv)

        assertTrue(result.transactions.isEmpty())
        assertEquals(1, result.skippedRows.size)
        assertTrue(result.skippedRows.single().reason.contains("timestamp", ignoreCase = true))
    }

    @Test
    fun `epoch seconds and eat local times are accepted`() {
        val csv = """
            timestamp,type,amount,balance
            1766134800,in,5.00,55.00
            2026-12-19 11:00:00,in,5.00,60.00
        """.trimIndent()

        val result = importer.import(csv)

        assertEquals(2, result.transactions.size)
        assertEquals(60.0, result.balance.current ?: 0.0, 0.001)
    }

    @Test
    fun `empty csv produces an empty result`() {
        val result = importer.import("")

        assertTrue(result.transactions.isEmpty())
        assertEquals(null, result.balance.current)
    }
}
