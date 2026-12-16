package com.amtel.autorecharge.presentation.account

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.amtel.autorecharge.presentation.theme.CasriDataAmtelTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Compose UI tests for the shared Account password field. No real credentials are used. */
@RunWith(AndroidJUnit4::class)
class AccountPasswordFieldTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun visibilityToggleFlipsAndTypedTextIsRetained() {
        val text = mutableStateOf("sample-password")
        val visible = mutableStateOf(false)
        var toggles = 0
        composeRule.setContent {
            CasriDataAmtelTheme {
                AccountPasswordField(
                    value = text.value,
                    onValueChange = { text.value = it },
                    label = "Password",
                    visible = visible.value,
                    onToggleVisibility = {
                        toggles++
                        visible.value = !visible.value
                    }
                )
            }
        }

        composeRule.onNodeWithText("Password").assertExists()
        composeRule.onNodeWithContentDescription("Show password").performClick()
        composeRule.onNodeWithContentDescription("Hide password").assertExists()

        assertEquals(1, toggles)
        assertTrue(visible.value)
        assertEquals("sample-password", text.value)
    }

    @Test
    fun inlineErrorIsShownWithoutClearingTypedText() {
        val text = mutableStateOf("typed")
        composeRule.setContent {
            CasriDataAmtelTheme {
                AccountPasswordField(
                    value = text.value,
                    onValueChange = { text.value = it },
                    label = "New password",
                    visible = false,
                    onToggleVisibility = {},
                    error = "Use at least 10 characters"
                )
            }
        }

        composeRule.onNodeWithText("Use at least 10 characters").assertExists()
        composeRule.onNodeWithText("New password").performTextInput("123")
        assertTrue(text.value.startsWith("typed"))
    }
}
