package com.amtel.autorecharge.domain.parser

import com.amtel.autorecharge.domain.model.ParsedSms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
    fun `parse MYCASH merchant variant with optional label and colon balance`() {
        val body = "-MYCASH- USD 0.20 Ayaad ka heshay ganacsade DHADHAN IYO DHEEF +252717999469 Tariikhda: On 14 Dec 2026 at 11:14AM Haraagaagu:waa USD7.34."
        val result = registry.parse("MYCASH", body) as? ParsedSms.Payment

        assertNotNull(result)
        assertEquals("DHADHAN IYO DHEEF", result?.senderName)
        assertEquals("717999469", result?.payingNumber)
        assertEquals(0.20, result?.amount ?: 0.0, 0.001)
        assertEquals(7.34, result?.balance ?: 0.0, 0.001)
    }

    @Test
    fun `parse MYCASH single-a balance spelling and dollar amounts`() {
        val body = "-MYCASH- waxaad \$1.50 ka heshay FARDOWSO CABDISHAKUUR MIRE +252717961195 Tariikhda: On 12 Dec 2026 at 05:13PM Haraagagu waa \$7.84."
        val result = registry.parse("MYCASH", body) as? ParsedSms.Payment

        assertNotNull(result)
        assertEquals(1.50, result?.amount ?: 0.0, 0.001)
        assertEquals(7.84, result?.balance ?: 0.0, 0.001)
    }

    @Test
    fun `parse MYCASH subscriber variant`() {
        val body = "-MYCASH- waxaad USD 0.50 ka heshay Khadar Axmed Yaasiin +252710001151 Tariikhda: On 14 Dec 2026 at 10:53AM Haraagaagu waa USD7.14."
        val result = registry.parse("MYCASH", body) as? ParsedSms.Payment

        assertNotNull(result)
        assertEquals("Khadar Axmed Yaasiin", result?.senderName)
        assertEquals("710001151", result?.payingNumber)
        assertEquals(0.50, result?.amount ?: 0.0, 0.001)
        assertEquals(7.14, result?.balance ?: 0.0, 0.001)
    }

    @Test
    fun `parse MYCASH name containing a hyphen`() {
        val body = "-MYCASH- waxaad USD 85.00 ka heshay AMAL EXPRESS LAAS-ANOOD +252633980111 Tariikhda: On 17 Dec 2026 at 08:14PM Haraagaagu waa USD85.48."
        val result = registry.parse("MYCASH", body) as? ParsedSms.Payment

        assertNotNull(result)
        assertEquals("AMAL EXPRESS LAAS-ANOOD", result?.senderName)
        assertEquals("633980111", result?.payingNumber)
        assertEquals(85.0, result?.amount ?: 0.0, 0.001)
        assertEquals(85.48, result?.balance ?: 0.0, 0.001)
    }

    @Test
    fun `outgoing MYCASH transfer is ignored`() {
        val body = "-MYCASH- USD 75.00 ayaad uwareejisay Cabdishakuur Axmed Aadan (+252717732796) Tariikhda: On 12 Dec 2026 at 07:26PM Haraagaagu waa USD10.84."

        assertEquals(null, registry.parse("MYCASH", body))
        assertEquals(null, registry.parseByProvider("MYCASH", "MYCASH", body))
    }

    @Test
    fun `Amtel airtime sale notification is not parsed as a MYCASH payment`() {
        val body = "You received Airtime from 252710000040 - mfsuser on 15/12/2026 09:59:52, TransactionID is 04366700000030524827; Amount is \$+5.00"

        assertEquals(null, registry.parseByProvider("MYCASH", "MYCASH", body))

        val sale = registry.parseByProvider("AMTEL_CONFIRM", "913", body)
            as? ParsedSms.AmtelConfirmation
        assertNotNull(sale)
        assertEquals("04366700000030524827", sale?.ref)
        assertEquals("710000040", sale?.rechargeNumber)
        assertEquals(5.0, sale?.amount ?: 0.0, 0.001)
        assertEquals(false, sale?.updatesEvcBalance)
        assertEquals(false, sale?.isTopUp)
    }

    @Test
    fun `Amtel airtime top-up updates the EVC balance`() {
        val body = "You received Airtime from 252710000040 - mfsuser on 22/12/2026 17:36:44, " +
            "TransactionID is 04373600000030830016; Amount is \$+10.00. " +
            "And you received commission \$+0.00. Now your balance is \$+10.25."

        val result = registry.parseByProvider("AMTEL_CONFIRM", "913", body)
            as? ParsedSms.AmtelConfirmation

        assertNotNull(result)
        assertEquals("04373600000030830016", result?.ref)
        assertEquals(10.0, result?.amount ?: 0.0, 0.001)
        assertEquals(10.25, result?.newEvcBalance ?: 0.0, 0.001)
        assertEquals(true, result?.updatesEvcBalance)
        assertEquals(true, result?.isTopUp)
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
    fun `timestamp-less identical payments collapse but a different balance stays distinct`() {
        val body = "[EVCPlus] \$0.1 ayaad ka Heshay FARDOWSA CABDIRAXMAAN MIRE (252907102026) via Sahal mfs, Haraagaagu waa \$5.05."
        val first = registry.parse("EVCPlus", body) as ParsedSms.Payment
        val second = registry.parse("EVCPlus", body) as ParsedSms.Payment
        val otherBalance = registry.parse("EVCPlus", body.replace("\$5.05", "\$5.15")) as ParsedSms.Payment

        assertEquals(first.uniqueKey, second.uniqueKey)
        assertEquals(first.fingerprint, second.fingerprint)
        assertTrue(first.uniqueKey != otherBalance.uniqueKey)
        assertTrue(first.fingerprint != otherBalance.fingerprint)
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

    @Test
    fun `outgoing SAHAL transfer is ignored`() {
        val body = "[SAHAL] Tix: 7681697197, \$ 10.5 ayaad u dirtay CABDIRAXMAAN AXMED MAXAMUUD(6290450) Tar 16/12/26 19:35:28, Haraagaagu waa \$0."

        assertNull(registry.parse("898", body))
        assertNull(registry.parseByProvider("SAHAL", "898", body))
    }

    @Test
    fun `parse received SAHAL sample with newline and seconds in timestamp`() {
        val body = "[SAHAL] Tix: 7682296901, Waxaad \$0.5 ka heshay  XALIIMO  XAASHI AXMED (907729902)\n Tar: 16/12/26 23:15:34, Haraagaagu waa \$7.1 Warbixinta Dhaqdhaqaaqa SAHAL kahel WAAFI http://onelink.to/waafi"
        val result = registry.parse("898", body) as? ParsedSms.Payment

        assertNotNull(result)
        assertEquals("SAHAL", result?.provider)
        assertEquals("SAHAL_TIX_7682296901", result?.uniqueKey)
        assertEquals("907729902", result?.payingNumber)
        assertEquals(0.5, result?.amount ?: 0.0, 0.001)
        assertEquals(7.1, result?.balance ?: 0.0, 0.001)
        assertTrue(result?.senderName?.startsWith("XALIIMO") == true)
        assertNotNull(result?.providerEventTimestamp)
    }

    @Test
    fun `parse received EVCPlus sample with bare number and lowercase balance`() {
        val body = "[-EVCPLUS-] waxaad \$0.49 ka heshay 0618803822, Tar: 16/12/26 07:37:41 haraagagu waa \$2.54.\nLa soo deg App-ka WAAFI http://onelink.to/waafi"
        val result = registry.parse("EVCPlus", body) as? ParsedSms.Payment

        assertNotNull(result)
        assertEquals("EVC", result?.provider)
        assertEquals("618803822", result?.payingNumber)
        assertEquals(0.49, result?.amount ?: 0.0, 0.001)
        assertEquals(2.54, result?.balance ?: 0.0, 0.001)
        assertTrue(result?.uniqueKey?.startsWith("EVC_618803822_0.49_") == true)
    }

    @Test
    fun `outgoing MYCASH transfer with ayaad uwareejisay is ignored`() {
        val body = "-MYCASH- USD 1.50 ayaad uwareejisay FARDOWSO CABDISHAKUUR MIRE (+252717961195) Tariikhda: On 16 Dec 2026 at 06:02PM Haraagaagu waa USD6.48."

        assertNull(registry.parse("MYCASH", body))
        assertNull(registry.parseByProvider("MYCASH", "MYCASH", body))
    }

    @Test
    fun `parse received MYCASH sample`() {
        val body = "-MYCASH- waxaad USD 10.00 ka heshay CABDIRAXMAAN AXMED MAXAMUD +252716290450 Tariikhda: On 16 Dec 2026 at 07:43PM Haraagaagu waa USD11.98."
        val result = registry.parse("MYCASH", body) as? ParsedSms.Payment

        assertNotNull(result)
        assertEquals("MYCASH", result?.provider)
        assertEquals("CABDIRAXMAAN AXMED MAXAMUD", result?.senderName)
        assertEquals("716290450", result?.payingNumber)
        assertEquals(10.0, result?.amount ?: 0.0, 0.001)
        assertEquals(11.98, result?.balance ?: 0.0, 0.001)
        assertTrue(result?.uniqueKey?.startsWith("MYCASH_716290450_10.0_") == true)
    }

    @Test
    fun `parse MYCASH Amtel top up without creating a payment`() {
        val body = "B1RTOP261217.1256.C9KDmb Confirmed On 17 Dec 2026 at 12:56PM.You top-uped USD 5.00 to +252717102026. Service charge USD 0.00."
        val result = registry.parse("MYCASH", body) as? ParsedSms.MyCashTopUp

        assertNotNull(result)
        assertEquals(listOf(5.0), result?.amounts)
        assertNotNull(result?.providerEventTimestamp)
    }

    @Test
    fun `capture MyCash top ups attached to an incoming payment`() {
        val body = "-MYCASH- waxaad USD 0.50 ka heshay MAXAMED HARIIR SHUGRI +252717619394 Tariikhda: On 16 Dec 2026 at 06:41PM Haraagaagu waa USD6.98.B1RTOP261216.1918.tlKqZC Confirmed On 16 Dec 2026 at 07:18PM.You top-uped USD 5.00 to +252717102026. Service charge USD 0.00."
        val result = registry.parse("MYCASH", body) as? ParsedSms.Payment

        assertNotNull(result)
        assertEquals(listOf(5.0), result?.myCashTopUpAmounts)
        assertEquals(0.5, result?.amount ?: 0.0, 0.001)
        assertEquals(6.98, result?.balance ?: 0.0, 0.001)
    }
}
