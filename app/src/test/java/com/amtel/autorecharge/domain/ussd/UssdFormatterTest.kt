package com.amtel.autorecharge.domain.ussd

import com.amtel.autorecharge.domain.model.PlanType
import org.junit.Assert.assertEquals
import org.junit.Test

class UssdFormatterTest {

    @Test
    fun `formatAmount whole numbers`() {
        assertEquals("1", UssdFormatter.formatAmount(1.0))
        assertEquals("10", UssdFormatter.formatAmount(10.0))
    }

    @Test
    fun `formatAmount decimals below one`() {
        assertEquals("01", UssdFormatter.formatAmount(0.1))
        assertEquals("025", UssdFormatter.formatAmount(0.25))
        assertEquals("05", UssdFormatter.formatAmount(0.5))
        assertEquals("05", UssdFormatter.formatAmount(0.50))
    }

    @Test
    fun `formatAmount decimals above one`() {
        assertEquals("2*5", UssdFormatter.formatAmount(2.5))
        assertEquals("5*5", UssdFormatter.formatAmount(5.5))
    }

    @Test
    fun `buildUssd with pin`() {
        val code = UssdFormatter.buildUssd(
            PlanType.BULAAL,
            "717277574",
            2.5,
            "1234"
        )
        assertEquals("*918*717277574*2*5*1234#", code)
    }

    @Test
    fun `buildUssd without pin`() {
        val code = UssdFormatter.buildUssd(
            PlanType.BULAAL,
            "717277574",
            1.0,
            ""
        )
        assertEquals("*918*717277574*1#", code)
    }

    @Test
    fun `buildUssd bulaal lite`() {
        val code = UssdFormatter.buildUssd(
            PlanType.BULAAL_LITE,
            "717277574",
            0.5,
            "1234"
        )
        assertEquals("*919*717277574*05*1234#", code)
    }

    @Test
    fun `buildUssd bulaal lite 0 25 uses bulaal zone 1 code`() {
        assertEquals(
            "*918*717277574*025*1234#",
            UssdFormatter.buildUssd(PlanType.BULAAL_LITE, "717277574", 0.25, "1234")
        )
        assertEquals(
            "*918*717277574*025#",
            UssdFormatter.buildUssd(PlanType.BULAAL_LITE, "717277574", 0.25, "")
        )
    }

    @Test
    fun `buildUssd bulaal lite 0 10 uses tanaad zone 2 code`() {
        assertEquals(
            "*970*717277574*01*1234#",
            UssdFormatter.buildUssd(PlanType.BULAAL_LITE, "717277574", 0.1, "1234")
        )
        assertEquals(
            "*970*717277574*01#",
            UssdFormatter.buildUssd(PlanType.BULAAL_LITE, "717277574", 0.1, "")
        )
    }

    @Test
    fun `buildUssd bulaal lite other amounts keep 919`() {
        assertEquals(
            "*919*717277574*05*1234#",
            UssdFormatter.buildUssd(PlanType.BULAAL_LITE, "717277574", 0.5, "1234")
        )
        assertEquals(
            "*919*717277574*2*1234#",
            UssdFormatter.buildUssd(PlanType.BULAAL_LITE, "717277574", 2.0, "1234")
        )
    }

    @Test
    fun `bulaal lite exception masking matches stored and dispatched codes`() {
        val quarter = "*918*717277574*025*PIN#"
        assertEquals(
            quarter,
            UssdFormatter.buildMaskedForStorage(PlanType.BULAAL_LITE, "717277574", 0.25, true)
        )
        assertEquals(
            quarter,
            UssdFormatter.maskForDisplay(
                PlanType.BULAAL_LITE,
                "717277574",
                0.25,
                "*918*717277574*025*1234#"
            )
        )
        val tenth = "*970*717277574*01*PIN#"
        assertEquals(
            tenth,
            UssdFormatter.buildMaskedForStorage(PlanType.BULAAL_LITE, "717277574", 0.1, true)
        )
        assertEquals(
            tenth,
            UssdFormatter.maskForDisplay(
                PlanType.BULAAL_LITE,
                "717277574",
                0.1,
                "*970*717277574*01*1234#"
            )
        )
    }

    @Test
    fun `buildUssd tanaad zone 1`() {
        val code = UssdFormatter.buildUssd(
            PlanType.TANAAD_ZONE_1,
            "717277574",
            0.1,
            "1234"
        )
        assertEquals("*914*717277574*01*1234#", code)
    }

    @Test
    fun `buildUssd tanaad zone 2`() {
        val code = UssdFormatter.buildUssd(
            PlanType.TANAAD_ZONE_2,
            "717277574",
            8.0,
            "1234"
        )
        assertEquals("*970*717277574*8*1234#", code)
    }

    @Test
    fun `maskForDisplay hides stored pin without masking no-pin codes`() {
        assertEquals(
            "*918*717277574*2*5*PIN#",
            UssdFormatter.maskForDisplay(
                PlanType.BULAAL,
                "717277574",
                2.5,
                "*918*717277574*2*5*9876#"
            )
        )
        assertEquals(
            "*918*717277574*1#",
            UssdFormatter.maskForDisplay(
                PlanType.BULAAL,
                "717277574",
                1.0,
                "*918*717277574*1#"
            )
        )
    }

    @Test
    fun `buildMaskedForStorage never embeds the actual pin`() {
        assertEquals(
            "*918*717277574*2*5*PIN#",
            UssdFormatter.buildMaskedForStorage(
                PlanType.BULAAL,
                "717277574",
                2.5,
                hasPin = true
            )
        )
        assertEquals(
            "*918*717277574*1#",
            UssdFormatter.buildMaskedForStorage(
                PlanType.BULAAL,
                "717277574",
                1.0,
                hasPin = false
            )
        )
    }

    @Test
    fun `maskForDisplay preserves an already masked stored pin`() {
        assertEquals(
            "*918*717277574*2*5*PIN#",
            UssdFormatter.maskForDisplay(
                PlanType.BULAAL,
                "717277574",
                2.5,
                "*918*717277574*2*5*PIN#"
            )
        )
    }
}
