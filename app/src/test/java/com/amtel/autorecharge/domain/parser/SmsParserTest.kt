package com.amtel.autorecharge.domain.parser

import com.amtel.autorecharge.domain.model.ParsedSms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsParserTest {

    private val registry = SmsParserRegistry(
        listOf(
            SahalSmsParser(),
            MyCashSmsParser(),
            EvcSmsParser(),
            AmtelConfirmParser()
        )
    )

    @Test
    fun `parse SAHAL sample A`() {
        val body = "[SAHAL] Tix: 7667953382, Waxaad \$0.5 ka heshay  XALIIMO  ABSHIR SHIRE (907938178) Tar: 12/12/26 16:56:51, Haraagaagu waa \$29.86 Warbixinta Dhaqdhaqaaqa SAHAL kahel WAAFI http://onelink.to/waafi"
        val result = registry.parse("898", body) as? ParsedSms.Payment

        assertNotNull(result)
        assertEquals("SAHAL", result?.provider)
        assertEquals("907938178", result?.payingNumber)
        assertEquals(0.5, result?.amount ?: 0.0, 0.001)
        assertEquals(29.86, result?.balance ?: 0.0, 0.001)
        assertEquals("SAHAL_TIX_7667953382", result?.uniqueKey)
        assertTrue(result?.senderName?.contains("XALIIMO") == true)
    }

    @Test
    fun `parse SAHAL sample B with 252 prefix`() {
        val body = "[SAHAL] Tix: 7650718532, Waxaad \$0.25 ka heshay  SHAAFI SHOP 4845409 (252904845409) Tar: 07/12/26 13:14:50, Haraagaagu waa \$0.4..."
        val result = registry.parse("898", body) as? ParsedSms.Payment

        assertNotNull(result)
        assertEquals("904845409", result?.payingNumber)
        assertEquals(0.25, result?.amount ?: 0.0, 0.001)
        assertEquals(0.4, result?.balance ?: 0.0, 0.001)
        assertEquals("SAHAL_TIX_7650718532", result?.uniqueKey)
    }

    @Test
    fun `parse SAHAL sample C via ZAAD without tix`() {
        val body = "[SAHAL] \$0.5 ayaad kaheshay BARKHADLE CABDIRAXMAAN CABDILAAHI CAWAD(252638287926) via Telesom ZAAD, Haraagaadu waa \$5.05."
        val result = registry.parse("898", body) as? ParsedSms.Payment

        assertNotNull(result)
        assertEquals("638287926", result?.payingNumber)
        assertEquals(0.5, result?.amount ?: 0.0, 0.001)
        assertEquals(5.05, result?.balance ?: 0.0, 0.001)
        assertTrue(result?.uniqueKey?.startsWith("SAHAL_638287926_0.5_5.05_") == true)
    }

    @Test
    fun `parse MYCASH sample`() {
        val body = "-MYCASH- waxaad USD 1.50 ka heshay FARDOWSO CABDISHAKUUR MIRE +252717961195 Tariikhda: On 12 Dec 2026 at 05:13PM Haraagaagu waa USD7.84."
        val result = registry.parse("MYCASH", body) as? ParsedSms.Payment

        assertNotNull(result)
        assertEquals("MYCASH", result?.provider)
        assertEquals("717961195", result?.payingNumber)
        assertEquals(1.50, result?.amount ?: 0.0, 0.001)
        assertEquals(7.84, result?.balance ?: 0.0, 0.001)
        assertTrue(result?.uniqueKey?.startsWith("MYCASH_717961195_1.5_") == true)
    }

    @Test
    fun `parse Amtel 913 confirmation`() {
        val body = "04363400000030417874 confirmed. You sell \$+0.50 of airtime to 716736063 on 12-12-2026 at 16:54:55 New EVC balance is \$+11.35."
        val result = registry.parse("913", body) as? ParsedSms.AmtelConfirmation

        assertNotNull(result)
        assertEquals("04363400000030417874", result?.ref)
        assertEquals(0.50, result?.amount ?: 0.0, 0.001)
        assertEquals("716736063", result?.rechargeNumber)
        assertEquals(11.35, result?.newEvcBalance ?: 0.0, 0.001)
    }

    @Test
    fun `parse EVC sample`() {
        val body = "[EVCPlus] \$0.1 ayaad ka Heshay FARDOWSA CABDIRAXMAAN MIRE (252907102026) via Sahal mfs, Haraagaagu waa \$5.05."
        val result = registry.parse("EVCPlus", body) as? ParsedSms.Payment

        assertNotNull(result)
        assertEquals("EVC", result?.provider)
        assertEquals("907102026", result?.payingNumber)
        assertEquals(0.1, result?.amount ?: 0.0, 0.001)
        assertEquals(5.05, result?.balance ?: 0.0, 0.001)
    }

    @Test
    fun `parse Amtel reversal confirmation`() {
        val body = "Reversal of transaction 04365800000030480368 has been successfully reversed on 14/12/2026 at 10:17:28, TransactionID is 04365800000030485298, and \$+0.50 is credited to your CPS account. New CPS account balance is \$+3.65."
        val result = registry.parse("913", body) as? ParsedSms.AmtelConfirmation

        assertNotNull(result)
        assertEquals("04365800000030485298", result?.ref)
        assertEquals("04365800000030480368", result?.reversedRef)
        assertEquals(0.50, result?.amount ?: 0.0, 0.001)
        assertTrue(result?.isReversal == true)
    }

    @Test
    fun `registry is case insensitive`() {
        val body = "-MYCASH- waxaad USD 1.50 ka heshay FARDOWSO CABDISHAKUUR MIRE +252717961195 Tariikhda: On 12 Dec 2026 at 05:13PM Haraagaagu waa USD7.84."
        val result = registry.parse("mycash", body)
        assertNotNull(result)
    }

    @Test
    fun `parseByProvider parses SAHAL body with a custom sender id`() {
        val body = "[SAHAL] Tix: 999999, Waxaad \$1 ka heshay NAME TEST (907000000) Tar: 01/01/26 12:00, Haraagaagu waa \$5."
        val result = registry.parseByProvider("SAHAL", "custom-sender", body) as? ParsedSms.Payment
        assertNotNull(result)
        assertEquals("SAHAL_TIX_999999", result?.uniqueKey)
        assertEquals("907000000", result?.payingNumber)
    }
}
