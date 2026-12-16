package com.amtel.autorecharge.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.amtel.autorecharge.presentation.theme.CasriDataAmtelTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Compose UI tests for SettingsSection collapse behavior. */
@RunWith(AndroidJUnit4::class)
class SettingsSectionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun nonCollapsibleSectionIsAlwaysVisibleAndHasNoToggle() {
        composeRule.setContent {
            CasriDataAmtelTheme {
                SettingsSection(
                    title = "Online account",
                    icon = Icons.Outlined.Lock,
                    collapsible = false
                ) {
                    Text("Account body")
                }
            }
        }

        composeRule.onNodeWithText("Account body").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Expand Online account").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Collapse Online account").assertDoesNotExist()

        composeRule.onNodeWithText("Online account").performClick()
        composeRule.onNodeWithText("Account body").assertIsDisplayed()
    }

    @Test
    fun collapsibleSectionStartsCollapsedAndExpandsOnTap() {
        composeRule.setContent {
            CasriDataAmtelTheme {
                SettingsSection(
                    title = "Appearance",
                    icon = Icons.Outlined.Palette,
                    initiallyExpanded = false
                ) {
                    Text("Appearance body")
                }
            }
        }

        composeRule.onNodeWithText("Appearance body").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Expand Appearance").performClick()
        composeRule.onNodeWithText("Appearance body").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Collapse Appearance").assertExists()
    }
}
