package com.amtel.autorecharge.domain.ussd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmtelPinRulesTest {

    @Test
    fun `empty PIN remains valid for interactive USSD`() {
        assertNull(AmtelPinRules.validationError(""))
    }

    @Test
    fun `non-empty PIN must contain at least four digits`() {
        assertEquals(
            "Amtel PIN must be at least 4 digits.",
            AmtelPinRules.validationError("123")
        )
        assertNull(AmtelPinRules.validationError("1234"))
    }

    @Test
    fun `PIN cannot contain non-digits`() {
        assertEquals(
            "Amtel PIN must contain digits only.",
            AmtelPinRules.validationError("12a4")
        )
    }
}
