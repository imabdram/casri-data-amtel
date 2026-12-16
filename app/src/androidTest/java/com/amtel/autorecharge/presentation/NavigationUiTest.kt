package com.amtel.autorecharge.presentation

import android.content.Context
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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
        // The first-run permission flow opens system dialogs that pause the activity, which hides
        // the app shell from the test. This test only verifies the navigation shell, so mark the
        // startup prompt complete before launching instead of requesting live permissions.
        context.getSharedPreferences("startup_permission_request", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("completed", true)
            .commit()

        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            // Compose roots are registered asynchronously after ActivityScenario.launch returns.
            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.onAllNodesWithText("Dashboard", substring = false)
                    .fetchSemanticsNodes(atLeastOneRootRequired = false)
                    .isNotEmpty()
            }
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

    private fun nodesWithText(text: String): Boolean =
        composeRule.onAllNodesWithText(text, substring = false)
            .fetchSemanticsNodes(atLeastOneRootRequired = false)
            .isNotEmpty()
}
