package com.amtel.autorecharge.domain.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class SmsFingerprintTest {

    private val minute = 1_700_000_000_000L

    @Test
    fun `same minute payments with different balances are distinct`() {
        val first = SmsFingerprint.build("EVC", "907000000", 0.5, 10.0, minute, "key")
        val second = SmsFingerprint.build("EVC", "907000000", 0.5, 9.5, minute, "key")

        assertNotEquals(first, second)
    }

    @Test
    fun `true duplicate with the same balance is rejected`() {
        val first = SmsFingerprint.build("EVC", "907000000", 0.5, 10.0, minute, "key")
        val duplicate = SmsFingerprint.build("EVC", "907000000", 0.5, 10.0, minute, "key")

        assertEquals(first, duplicate)
    }

    @Test
    fun `missing balance keeps the fingerprint stable`() {
        val first = SmsFingerprint.build("EVC", "907000000", 0.5, null, minute, "key")
        val duplicate = SmsFingerprint.build("EVC", "907000000", 0.5, null, minute, "key")

        assertEquals(first, duplicate)
    }
}
