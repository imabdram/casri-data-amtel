package com.amtel.autorecharge.domain.ussd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CustomerNumberRulesTest {

    @Test
    fun `accepts supported payer formats with and without leading zero`() {
        assertNull(CustomerNumberRules.paymentNumberError("0901234567"))
        assertNull(CustomerNumberRules.paymentNumberError("901234567"))
        assertNull(CustomerNumberRules.paymentNumberError("0611234567"))
        assertNull(CustomerNumberRules.paymentNumberError("611234567"))
        assertNull(CustomerNumberRules.paymentNumberError("0631234567"))
        assertNull(CustomerNumberRules.paymentNumberError("631234567"))
        assertNull(CustomerNumberRules.paymentNumberError("0711234567"))
        assertNull(CustomerNumberRules.paymentNumberError("711234567"))
        assertNull(CustomerNumberRules.paymentNumberError("061 123 4567"))
    }

    @Test
    fun `rejects unsupported payer prefixes and lengths`() {
        assertEquals(
            "Payment number must be 090xxxxxxx / 90xxxxxxx, 061xxxxxxx / 61xxxxxxx, 063xxxxxxx / 63xxxxxxx, or 071xxxxxxx / 71xxxxxxx.",
            CustomerNumberRules.paymentNumberError("0811234567")
        )
        assertEquals(
            "Payment number must be 090xxxxxxx / 90xxxxxxx, 061xxxxxxx / 61xxxxxxx, 063xxxxxxx / 63xxxxxxx, or 071xxxxxxx / 71xxxxxxx.",
            CustomerNumberRules.paymentNumberError("90123456")
        )
    }

    @Test
    fun `accepts Amtel recharge format with and without leading zero`() {
        assertNull(CustomerNumberRules.rechargeNumberError("0711234567"))
        assertNull(CustomerNumberRules.rechargeNumberError("711234567"))
        assertNull(CustomerNumberRules.rechargeNumberError("071 123 4567"))
    }

    @Test
    fun `rejects unsupported Amtel prefixes and lengths`() {
        assertEquals(
            "Amtel recharge number must be 071xxxxxxx or 71xxxxxxx.",
            CustomerNumberRules.rechargeNumberError("0611234567")
        )
        assertEquals(
            "Amtel recharge number must be 071xxxxxxx or 71xxxxxxx.",
            CustomerNumberRules.rechargeNumberError("71123456")
        )
    }

    @Test
    fun `rejects non digit characters other than common formatting`() {
        assertEquals(
            "Payment number must contain digits only.",
            CustomerNumberRules.paymentNumberError("09012345ab")
        )
    }
}
