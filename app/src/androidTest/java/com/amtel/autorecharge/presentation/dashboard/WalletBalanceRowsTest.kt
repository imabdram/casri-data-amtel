package com.amtel.autorecharge.presentation.dashboard

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.amtel.autorecharge.domain.model.WalletBalance
import com.amtel.autorecharge.domain.model.WalletType
import com.amtel.autorecharge.presentation.theme.CasriDataAmtelTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Compose tests for the wallet line inside the Dashboard balance card. */
@RunWith(AndroidJUnit4::class)
class WalletBalanceRowsTest {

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
                WalletBalanceRows(
                    rows = rows,
                    loading = loading,
                    error = error,
                    contentColor = Color.Black
                )
            }
        }
    }

    @Test
    fun showsMyCashWhenOptionalWalletsAreUnavailable() {
        show(WalletBalanceSummary.rows(emptyList(), now))

        composeRule.onNodeWithText(WalletType.MYCASH.displayName).assertIsDisplayed()
        composeRule.onNodeWithText("Not received yet").assertIsDisplayed()
    }

    @Test
    fun showsBalanceAndStaleState() {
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

        composeRule.onNodeWithText("$10.25").assertIsDisplayed()
        composeRule.onNodeWithText("Stale").assertIsDisplayed()
    }

    @Test
    fun showsLoadingState() {
        show(rows = emptyList(), loading = true)
        composeRule.onNodeWithText("Loading balances…").assertIsDisplayed()
    }

    @Test
    fun showsErrorStateWithoutInventingBalances() {
        show(
            rows = WalletBalanceSummary.rows(emptyList(), now),
            error = "Wallet balances could not be loaded."
        )
        composeRule.onNodeWithText("Wallet balances could not be loaded.").assertIsDisplayed()
        composeRule.onNodeWithText("Not received yet").assertIsDisplayed()
    }
}
