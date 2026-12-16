package com.amtel.autorecharge.presentation.unknown

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

/**
 * Compose UI tests for the Unknown Payments list. Uses fixed simulated payments only; no payment
 * is dismissed, ignored, matched, or recharged for real (callbacks are captured by the test).
 */
@RunWith(AndroidJUnit4::class)
class UnknownPaymentsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun atDaysAgo(daysAgo: Int, hour: Int = 10): Long =
        Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -daysAgo)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private val now = System.currentTimeMillis()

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

    private fun showList(
        payments: List<UnknownPaymentEntity>,
        onAddCustomer: (UnknownPaymentEntity) -> Unit = {},
        onDismiss: (UnknownPaymentEntity) -> Unit = {},
        onIgnore: (UnknownPaymentEntity) -> Unit = {}
    ) {
        composeRule.setContent {
            CasriDataAmtelTheme {
                var filter by remember { mutableStateOf(UnknownPaymentFilter.TODAY) }
                UnknownPaymentsList(
                    payments = payments,
                    onAddCustomer = onAddCustomer,
                    onDismiss = onDismiss,
                    onIgnore = onIgnore,
                    selectedFilter = filter,
                    onFilterChange = { filter = it },
                    now = now
                )
            }
        }
    }

    @Test
    fun todayFilterShowsCountsAndReadableCard() {
        val todayPayment = payment(1, "Today Customer", "717000111", 5.25, now)
        val olderPayment = payment(2, "Older Customer", "717000222", 1.50, atDaysAgo(1))

        showList(listOf(todayPayment, olderPayment))

        composeRule.onNodeWithText("Today (1)", substring = false).assertIsDisplayed()
        composeRule.onNodeWithText("All (2)", substring = false).assertIsDisplayed()
        composeRule.onNodeWithText("Today Customer").assertIsDisplayed()
        composeRule.onNodeWithText("Payment number 717000111").assertIsDisplayed()
        composeRule.onNodeWithText("\$5.25").assertIsDisplayed()
        composeRule.onNodeWithText("Today ·", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Older Customer").assertDoesNotExist()
    }

    @Test
    fun emptyTodayWithOlderPaymentsOffersShowAll() {
        val olderPayment = payment(2, "Older Customer", "717000222", 1.50, atDaysAgo(2))

        showList(listOf(olderPayment))

        composeRule.onNodeWithText("No payments today").assertIsDisplayed()
        composeRule.onNodeWithText("Older unknown payments are waiting in All.").assertIsDisplayed()
        composeRule.onNodeWithText("Show all").performClick()
        composeRule.onNodeWithText("Older Customer").assertIsDisplayed()
    }

    @Test
    fun allViewGroupsByTodayYesterdayAndEarlier() {
        showList(
            listOf(
                payment(1, "Today Customer", "717000111", 5.25, now),
                payment(2, "Yesterday Customer", "717000222", 2.0, atDaysAgo(1)),
                payment(3, "Earlier Customer", "717000333", 1.0, atDaysAgo(3))
            )
        )

        composeRule.onNodeWithText("All (3)", substring = false).performClick()

        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithText("Yesterday").assertIsDisplayed()
        composeRule.onNodeWithText("Earlier").assertIsDisplayed()
        composeRule.onNodeWithText("Yesterday Customer").assertIsDisplayed()
        composeRule.onNodeWithText("Earlier Customer").assertIsDisplayed()
    }

    @Test
    fun cardShowsClearActionLabelsAndHelperText() {
        showList(listOf(payment(1, "Today Customer", "717000111", 5.25, now)))

        composeRule.onNodeWithText("Add customer").assertIsDisplayed()
        composeRule.onNodeWithText("Dismiss this payment").assertIsDisplayed()
        composeRule.onNodeWithText("Ignore future payments from this number").assertIsDisplayed()
        composeRule.onNodeWithText(
            "Dismiss removes this item only. Ignore stops future payments from this number."
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Ignore number").assertDoesNotExist()
        composeRule.onNodeWithText("Dismiss").assertDoesNotExist()
    }

    @Test
    fun dismissActionOnlyReportsTheCurrentPayment() {
        var dismissed: UnknownPaymentEntity? = null
        val item = payment(1, "Today Customer", "717000111", 5.25, now)
        showList(listOf(item), onDismiss = { dismissed = it })

        composeRule.onNodeWithText("Dismiss this payment").performClick()

        assert(dismissed == item)
    }

    @Test
    fun ignoreDialogConfirmsOrCancelsWithoutChangingBehavior() {
        val item = payment(1, "Today Customer", "717000111", 5.25, now)
        var confirmed = 0
        var cancelled = 0
        composeRule.setContent {
            CasriDataAmtelTheme {
                IgnoreNumberDialog(
                    payment = item,
                    onConfirm = { confirmed++ },
                    onDismiss = { cancelled++ }
                )
            }
        }

        composeRule.onNodeWithText("Ignore future payments from this number?").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Ignore number").assertDoesNotExist()

        assert(cancelled == 1)
        assert(confirmed == 0)
    }
}
