package com.amtel.autorecharge.presentation

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationUiTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Test
    fun primaryNavigationShowsMainTabsAndRemovedAutomationRouteIsGone() {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        completeStartupPrompts(context)

        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            waitForText("Dashboard")
            assertTrue(nodesWithText("Dashboard"))
            assertTrue(nodesWithText("Customers"))
            assertTrue(nodesWithText("Transactions"))
            assertTrue(nodesWithText("Settings"))
            // The redundant Automation screen and its route were removed; it must not appear
            // in navigation.
            assertTrue(nodesWithText("Automation").not())
        } finally {
            scenario.close()
        }
    }

    @Test
    fun dashboardUnknownQuickActionKeepsBottomNavigationUsable() {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        completeStartupPrompts(context)

        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            waitForText("Casri Data Amtel")

            // Dashboard quick action -> Unknown payments.
            composeRule.onAllNodesWithText("Unknown payments")[0].performClick()
            waitForText("Unknown payments")

            // The bottom bar must remain visible and usable on the Unknown screen.
            composeRule.onNodeWithTag("tab_dashboard").assertIsDisplayed()
            composeRule.onNodeWithTag("tab_unknown_payments").assertIsDisplayed()
            composeRule.onNodeWithTag("tab_customers").assertIsDisplayed()
            composeRule.onNodeWithTag("tab_transactions").assertIsDisplayed()
            composeRule.onNodeWithTag("tab_settings").assertIsDisplayed()

            composeRule.onNodeWithTag("tab_customers").performClick()
        waitForText("Search name or number")

            composeRule.onNodeWithTag("tab_transactions").performClick()
            waitForText("Search by phone, name or transaction ID")

            composeRule.onNodeWithTag("tab_settings").performClick()
            waitForText("Online account")

            composeRule.onNodeWithTag("tab_dashboard").performClick()
            waitForText("Casri Data Amtel")
        } finally {
            scenario.close()
        }
    }

    private fun completeStartupPrompts(context: Context) {
        // The first-run permission flow opens system dialogs that pause the activity, and the
        // optional account prompt can cover the app shell. Mark both as seen so these tests
        // exercise navigation only.
        context.getSharedPreferences("startup_permission_request", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("completed", true)
            .putBoolean("account_prompt_seen", true)
            .commit()
        // Last-tab memory must not decide where a navigation test starts.
        context.getSharedPreferences("casri_navigation", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    private fun waitForText(text: String) {
        composeRule.waitUntil(timeoutMillis = 10_000) { nodesWithText(text) }
    }

    private fun nodesWithText(text: String): Boolean =
        composeRule.onAllNodesWithText(text, substring = false)
            .fetchSemanticsNodes(atLeastOneRootRequired = false)
            .isNotEmpty()
}
