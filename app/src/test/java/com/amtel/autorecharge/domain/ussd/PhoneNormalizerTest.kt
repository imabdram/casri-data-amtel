package com.amtel.autorecharge.domain.ussd

import org.junit.Assert.assertEquals
import org.junit.Test

class PhoneNormalizerTest {

    @Test
    fun `normalize strips plus prefix`() {
        assertEquals("907102026", PhoneNormalizer.normalize("+252907102026"))
    }

    @Test
    fun `normalize strips 252 prefix`() {
        assertEquals("907102026", PhoneNormalizer.normalize("252907102026"))
    }

    @Test
    fun `normalize strips leading zero`() {
        assertEquals("907102026", PhoneNormalizer.normalize("0907102026"))
    }

    @Test
    fun `normalize handles amtel number with plus`() {
        assertEquals("717961195", PhoneNormalizer.normalize("+252717961195"))
    }

    @Test
    fun `normalize handles amtel number with leading zero`() {
        assertEquals("717961195", PhoneNormalizer.normalize("0717961195"))
    }

    @Test
    fun `normalize removes spaces hyphens parentheses`() {
        assertEquals("907102026", PhoneNormalizer.normalize("+252 (90) 710-2026"))
    }

    @Test
    fun `normalize handles empty input`() {
        assertEquals("", PhoneNormalizer.normalize(""))
        assertEquals("", PhoneNormalizer.normalize(null))
    }
}
