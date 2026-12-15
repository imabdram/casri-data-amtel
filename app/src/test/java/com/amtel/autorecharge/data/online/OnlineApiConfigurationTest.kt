package com.amtel.autorecharge.data.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnlineApiConfigurationTest {
    @Test
    fun blankApiUrlHasActionableConfigurationMessage() {
        assertEquals(
            OnlineApiConfiguration.MISSING_URL_MESSAGE,
            OnlineApiConfiguration.missingUrlMessage("  ")
        )
        assertNull(OnlineApiConfiguration.missingUrlMessage("https://api.example.test"))
    }
}
