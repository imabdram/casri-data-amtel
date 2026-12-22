package com.amtel.autorecharge.domain.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmsProviderHeaderTest {

    @Test
    fun `reads the provider from the start of the message`() {
        assertEquals("SAHAL", SmsProviderHeader.providerOf("[SAHAL] Waxaad \$0.5 ka heshay TEST"))
        assertEquals("EVC", SmsProviderHeader.providerOf("[EVCPlus] \$0.1 ayaad ka Heshay TEST"))
        assertEquals("EVC", SmsProviderHeader.providerOf("[-EVCPLUS-] waxaad \$0.49 ka heshay 0618803822"))
        assertEquals("MYCASH", SmsProviderHeader.providerOf("-MYCASH- waxaad USD 1.50 ka heshay TEST"))
    }

    @Test
    fun `leading whitespace and a newline are ignored`() {
        assertEquals("SAHAL", SmsProviderHeader.providerOf("\n  [SAHAL] Tix: 1, Waxaad \$0.5 ka heshay TEST"))
    }

    @Test
    fun `a mention inside the text is not a header`() {
        assertNull(SmsProviderHeader.providerOf("\$0.5 ayaad kaheshay TEST via Telesom ZAAD, Haraagaadu waa \$5.05."))
    }

    @Test
    fun `unknown and empty messages have no provider`() {
        assertNull(SmsProviderHeader.providerOf(""))
        assertNull(SmsProviderHeader.providerOf("Your parcel is ready for pickup"))
    }
}
