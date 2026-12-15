package com.amtel.autorecharge.presentation.unknown

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.presentation.theme.CasriDataAmtelTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Calendar

@RunWith(AndroidJUnit4::class)
class UnknownPaymentsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun todayFilterShowsReadablePaymentAndAllIncludesOlderPayments() {
        val now = System.currentTimeMillis()
        val yesterday = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, -1)
        }.timeInMillis
        val todayPayment = payment(
            id = 1,
            name = "Today Customer",
            number = "717000111",
            amount = 5.25,
            timestamp = now
        )
        val olderPayment = payment(
            id = 2,
            name = "Older Customer",
            number = "717000222",
            amount = 1.50,
            timestamp = yesterday
        )

        composeRule.setContent {
            CasriDataAmtelTheme {
                UnknownPaymentsList(
                    payments = listOf(todayPayment, olderPayment),
                    onAddCustomer = {},
                    onDismiss = {},
                    onIgnore = {}
                )
            }
        }

        composeRule.onNodeWithText("Today", substring = false).assertIsDisplayed()
        composeRule.onNodeWithText("All", substring = false).assertIsDisplayed()
        composeRule.onNodeWithText("Today Customer").assertIsDisplayed()
        composeRule.onNodeWithText("717000111").assertIsDisplayed()
        composeRule.onNodeWithText("\$5.25").assertIsDisplayed()
        composeRule.onNodeWithText("Received", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Older Customer").assertDoesNotExist()

        composeRule.onNodeWithText("All", substring = false).performClick()
        composeRule.onNodeWithText("Older Customer").assertIsDisplayed()
    }

    private fun payment(
        id: Long,
        name: String,
        number: String,
        amount: Double,
        timestamp: Long
    ) = UnknownPaymentEntity(
        id = id,
        uniqueKey = "test-$id",
        provider = "MYCASH",
        senderName = name,
        payingNumber = number,
        amount = amount,
        rawSms = "simulated payment",
        timestamp = timestamp
    )
}
