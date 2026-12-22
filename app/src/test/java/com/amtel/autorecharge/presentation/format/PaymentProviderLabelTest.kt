package com.amtel.autorecharge.presentation.format

import org.junit.Assert.assertEquals
import org.junit.Test

class PaymentProviderLabelTest {

    @Test
    fun `EVCPlus payments are labelled EVCPLUS, never EVC`() {
        assertEquals("EVCPLUS", paymentProviderLabel("EVC", "[-EVCPLUS-] waxaad \$0.49 ka heshay 0618803822"))
    }

    @Test
    fun `receiving methods keep their own names`() {
        assertEquals("Sahal", paymentProviderLabel("SAHAL", "[SAHAL] Waxaad \$0.5 ka heshay TEST"))
        assertEquals("Zaad", paymentProviderLabel("SAHAL", "[SAHAL] \$0.5 kaheshay TEST via Telesom ZAAD"))
        assertEquals("MyCash", paymentProviderLabel("MYCASH", "-MYCASH- waxaad USD 1.50 ka heshay TEST"))
    }

    @Test
    fun `unknown provider is shown as received`() {
        assertEquals("MANUAL", paymentProviderLabel("MANUAL", ""))
    }
}
