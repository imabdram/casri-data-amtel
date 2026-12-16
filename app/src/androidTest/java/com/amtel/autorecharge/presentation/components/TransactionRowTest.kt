package com.amtel.autorecharge.presentation.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.amtel.autorecharge.data.local.model.TransactionListItem
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.presentation.theme.CasriDataAmtelTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Compose UI tests for the transaction row reason and actions. No recharge is performed. */
@RunWith(AndroidJUnit4::class)
class TransactionRowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun failedItem() = TransactionListItem(
        id = 1L,
        customerId = 2L,
        customerName = "Test Customer",
        payingNumber = "0711111111",
        rechargeNumber = "717277574",
        amount = 2.5,
        plan = PlanType.BULAAL,
        status = TransactionStatus.FAILED,
        timestamp = 1L,
        errorMessage = "USSD request timed out"
    )

    @Test
    fun failedRowShowsReasonAndRetryInvokesCallback() {
        var reviews = 0
        var retries = 0
        composeRule.setContent {
            CasriDataAmtelTheme {
                TransactionRow(
                    transaction = failedItem(),
                    onClick = { reviews++ },
                    onRetry = { retries++ }
                )
            }
        }

        composeRule.onNodeWithText("USSD request timed out").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").performClick()

        assertEquals(1, retries)
        assertEquals(0, reviews)
    }

    @Test
    fun reviewActionOpensDetailsCallback() {
        var reviews = 0
        composeRule.setContent {
            CasriDataAmtelTheme {
                TransactionRow(
                    transaction = failedItem(),
                    onClick = { reviews++ },
                    onRetry = {}
                )
            }
        }

        composeRule.onNodeWithText("Review").performClick()

        assertEquals(1, reviews)
    }

    @Test
    fun manualReviewRowHasNoRetryAction() {
        composeRule.setContent {
            CasriDataAmtelTheme {
                TransactionRow(
                    transaction = failedItem().copy(status = TransactionStatus.MANUAL_REVIEW),
                    onClick = {},
                    onRetry = {}
                )
            }
        }

        composeRule.onNodeWithText("Review").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").assertDoesNotExist()
    }
}
