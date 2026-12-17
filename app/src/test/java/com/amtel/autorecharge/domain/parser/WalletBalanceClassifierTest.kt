package com.amtel.autorecharge.domain.parser

import com.amtel.autorecharge.domain.model.ParsedSms
import com.amtel.autorecharge.domain.model.WalletType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WalletBalanceClassifierTest {

    private fun payment(
        provider: String,
        body: String,
        balance: Double? = 10.0
    ) = ParsedSms.Payment(
        provider = provider,
        senderName = "Synthetic",
        payingNumber = "710000001",
        amount = 0.5,
        balance = balance,
        rawSms = body,
        uniqueKey = "key-$provider",
        timestamp = 1_700_000_000_000L,
        fingerprint = "fp-$provider"
    )

    @Test
    fun `parses a Sahal balance`() {
        val result = WalletBalanceClassifier.classify(
            payment("SAHAL", "Waxaad \$0.5 ka heshay TEST (710000001), Haraagaagu waa \$10.25", balance = 10.25)
        )
        assertEquals(WalletBalanceUpdate(WalletType.SAHAL, 10.25, "USD"), result)
    }

    @Test
    fun `parses an EVCPLUS balance`() {
        val result = WalletBalanceClassifier.classify(
            payment("EVC", "waxaad \$0.49 ka heshay 0618803822, haraagagu waa \$2.54", balance = 2.54)
        )
        assertEquals(WalletBalanceUpdate(WalletType.EVCPLUS, 2.54, "USD"), result)
    }

    @Test
    fun `parses a MyCash balance`() {
        val result = WalletBalanceClassifier.classify(
            payment("MYCASH", "-MYCASH- waxaad USD 1.50 ka heshay TEST +252717961195 Haraagaagu waa USD7.84", balance = 7.84)
        )
        assertEquals(WalletBalanceUpdate(WalletType.MYCASH, 7.84, "USD"), result)
    }

    @Test
    fun `parses a Zaad balance from the trusted Sahal Telesom ZAAD message`() {
        val result = WalletBalanceClassifier.classify(
            payment(
                "SAHAL",
                "[SAHAL] \$0.5 ayaad kaheshay TEST(252638287926) via Telesom ZAAD, Haraagaadu waa \$5.05.",
                balance = 5.05
            )
        )
        assertEquals(WalletBalanceUpdate(WalletType.ZAAD, 5.05, "USD"), result)
    }

    @Test
    fun `rejects a message without a balance`() {
        assertNull(
            WalletBalanceClassifier.classify(
                payment("SAHAL", "Waxaad \$0.5 ka heshay TEST (710000001)", balance = null)
            )
        )
    }

    @Test
    fun `rejects ambiguous multiple balance values`() {
        assertNull(
            WalletBalanceClassifier.classify(
                payment(
                    "SAHAL",
                    "Haraagaagu waa \$10.00. Haraagaagu waa \$9.00",
                    balance = 10.0
                )
            )
        )
    }

    @Test
    fun `rejects a balance that does not match the parser value`() {
        assertNull(
            WalletBalanceClassifier.classify(
                payment("SAHAL", "Haraagaagu waa \$10.00", balance = 11.0)
            )
        )
    }

    @Test
    fun `rejects ambiguous currency`() {
        assertNull(
            WalletBalanceClassifier.classify(
                payment("SAHAL", "Haraagaagu waa \$10.00 SLSH")
            )
        )
    }

    @Test
    fun `rejects an untrusted provider`() {
        assertNull(
            WalletBalanceClassifier.classify(
                payment("MANUAL", "Haraagaagu waa \$10.00")
            )
        )
    }

    @Test
    fun `rejects negative balances`() {
        assertNull(
            WalletBalanceClassifier.classify(
                payment("SAHAL", "Haraagaagu waa -\$10.00", balance = -10.0)
            )
        )
    }
}
