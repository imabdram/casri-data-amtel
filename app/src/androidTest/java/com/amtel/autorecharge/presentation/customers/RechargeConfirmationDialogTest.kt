package com.amtel.autorecharge.presentation.customers

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.presentation.components.RechargeConfirmationDialog
import com.amtel.autorecharge.presentation.theme.CasriDataAmtelTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compose UI tests for the reusable final recharge confirmation dialog.
 *
 * Uses fixed sample data only; the confirm/dismiss callbacks are captured by the test and never
 * touch the USSD queue or perform a real recharge.
 */
@RunWith(AndroidJUnit4::class)
class RechargeConfirmationDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun dialogShowsCustomerNumberPlanAndAmount() {
        composeRule.setContent {
            CasriDataAmtelTheme {
                RechargeConfirmationDialog(
                    customerName = "Test Customer",
                    rechargeNumber = "717277574",
                    plan = PlanType.BULAAL,
                    amount = 2.5,
                    onConfirm = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithText("Confirm recharge").assertIsDisplayed()
        composeRule.onNodeWithText("Customer: Test Customer").assertIsDisplayed()
        composeRule.onNodeWithText("Amtel number: 717277574").assertIsDisplayed()
        composeRule.onNodeWithText("Plan: Bulaal").assertIsDisplayed()
        composeRule.onNodeWithText("Amount: \$2.50").assertIsDisplayed()
    }

    @Test
    fun confirmInvokesCallbackOnlyOnceOnDoubleTap() {
        var confirmed = 0
        composeRule.setContent {
            CasriDataAmtelTheme {
                RechargeConfirmationDialog(
                    customerName = "Test Customer",
                    rechargeNumber = "717277574",
                    plan = PlanType.BULAAL,
                    amount = 2.5,
                    onConfirm = { confirmed++ },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithText("Send recharge").performClick()
        composeRule.onNodeWithText("Send recharge").performClick()

        assertEquals(1, confirmed)
    }

    @Test
    fun cancelInvokesDismissWithoutConfirming() {
        var confirmed = 0
        var dismissed = 0
        composeRule.setContent {
            CasriDataAmtelTheme {
                RechargeConfirmationDialog(
                    customerName = "Test Customer",
                    rechargeNumber = "717277574",
                    plan = PlanType.BULAAL,
                    amount = 2.5,
                    onConfirm = { confirmed++ },
                    onDismiss = { dismissed++ }
                )
            }
        }

        composeRule.onNodeWithText("Cancel").performClick()

        assertEquals(0, confirmed)
        assertEquals(1, dismissed)
    }
}
