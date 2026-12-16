package com.amtel.autorecharge.presentation.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsPinSectionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun rapidPinEdits_keepLatestInput_andDoNotLoseCharactersFromStaleState() {
        var pin by mutableStateOf("")
        var pinError: String? = null
        val seen = mutableListOf<String>()

        composeRule.setContent {
            PinSectionContent(
                pin = pin,
                pinError = pinError,
                onPinChange = {
                    seen += it
                    pin = it
                    pinError = when {
                        it.isBlank() -> null
                        it.length < 4 -> "Amtel PIN must be at least 4 digits."
                        else -> null
                    }
                }
            )
        }

        val field = composeRule.onNodeWithText("Amtel PIN")
        field.performClick()
        field.performTextInput("1")
        field.performTextInput("2")
        field.performTextInput("3")
        field.performTextInput("4")

        // Simulate a stale async emission/reset while user is still editing.
        pin = "12"
        pinError = "Amtel PIN must be at least 4 digits."
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Amtel PIN").assertTextContains("1234")
        assertEquals("1234", seen.last())
        assertEquals(null, pinError)

        composeRule.onNodeWithText("Amtel PIN").performTextClearance()
        composeRule.onNodeWithText("Amtel PIN").performTextInput("9876")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Amtel PIN").assertTextContains("9876")
        assertEquals("9876", seen.last())
        assertEquals(null, pinError)
    }
}
