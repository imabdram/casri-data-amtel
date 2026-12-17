package com.amtel.autorecharge.presentation.dashboard

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.amtel.autorecharge.domain.model.WalletBalance
import com.amtel.autorecharge.domain.model.WalletType
import com.amtel.autorecharge.presentation.theme.CasriDataAmtelTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Compose tests for wallet loading, empty, stale, and error states. */
@RunWith(AndroidJUnit4::class)
class WalletBalancesCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val now = 1_700_000_000_000L

    private fun show(
        rows: List<WalletBalanceRow>,
        loading: Boolean = false,
        error: String? = null
    ) {
        composeRule.setContent {
            CasriDataAmtelTheme {
                WalletBalancesCard(rows = rows, loading = loading, error = error, now = now)
            }
        }
    }

    @Test
    fun showsAllWalletsWithUnavailableInsteadOfZero() {
        show(WalletBalanceSummary.rows(emptyList(), now))

        WalletType.entries.forEach { wallet ->
            composeRule.onNodeWithText(wallet.displayName).assertIsDisplayed()
        }
        composeRule.onAllNodesWithText("Unavailable").assertCountEquals(WalletType.entries.size)
    }

    @Test
    fun showsBalanceCurrencySourceAndStaleState() {
        val rows = WalletBalanceSummary.rows(
            listOf(
                WalletBalance(
                    WalletType.SAHAL,
                    balance = 10.25,
                    currency = "USD",
                    updatedAt = now - 10 * 60_000
                ),
                WalletBalance(
                    WalletType.MYCASH,
                    balance = 3.0,
                    currency = "USD",
                    updatedAt = now - 2 * 24 * 60 * 60_000
                )
            ),
            now
        )
        show(rows)

        composeRule.onNodeWithText("USD 10.25").assertIsDisplayed()
        composeRule.onNodeWithText("From SMS · 10 min ago").assertIsDisplayed()
        composeRule.onNodeWithText("Stale").assertIsDisplayed()
    }

    @Test
    fun showsLoadingState() {
        show(rows = emptyList(), loading = true)
        composeRule.onNodeWithText("Loading balances…").assertIsDisplayed()
    }

    @Test
    fun showsErrorStateWithoutInventingBalances() {
        show(rows = WalletBalanceSummary.rows(emptyList(), now), error = "Wallet balances could not be loaded.")
        composeRule.onNodeWithText("Wallet balances could not be loaded.").assertIsDisplayed()
        composeRule.onAllNodesWithText("Unavailable").assertCountEquals(WalletType.entries.size)
    }
}
