package com.amtel.autorecharge.presentation.customers

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.amtel.autorecharge.data.local.entity.BundleEntity
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.presentation.theme.CasriDataAmtelTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compose UI tests for the Add/Edit customer form.
 *
 * These tests use in-memory sample data only. They never touch the database, the USSD queue, or a
 * real recharge; the save/recharge callbacks are captured by the test.
 */
@RunWith(AndroidJUnit4::class)
class AddCustomerFormTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleBundles = listOf(
        BundleEntity(plan = PlanType.BULAAL, amount = 0.25, label = "10h Unl"),
        BundleEntity(plan = PlanType.BULAAL, amount = 1.0, label = "3d Unl"),
        BundleEntity(plan = PlanType.BULAAL, amount = 2.5, label = "Weekly Unl")
    )

    private fun showForm(
        customer: CustomerEntity? = null,
        onSave: (CustomerEntity) -> Unit = {},
        onSaveAndSend: (CustomerEntity, Double) -> Unit = { _, _ -> },
        onCheckPaymentNumberDuplicate: suspend (String, Long) -> Boolean = { _, _ -> false },
        onCheckAmtelNumberDuplicate: suspend (String, Long) -> Boolean = { _, _ -> false }
    ) {
        composeRule.setContent {
            CasriDataAmtelTheme {
                AddEditCustomerForm(
                    customer = customer,
                    bundles = sampleBundles,
                    onCheckPaymentNumberDuplicate = onCheckPaymentNumberDuplicate,
                    onCheckAmtelNumberDuplicate = onCheckAmtelNumberDuplicate,
                    onDismiss = {},
                    onSave = onSave,
                    onSaveAndSend = onSaveAndSend
                )
            }
        }
        // The form is hosted in a dialog window, so wait for its composition to be attached
        // before the first assertion runs.
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(CustomerFormTags.NAME)
                .fetchSemanticsNodes(atLeastOneRootRequired = false)
                .isNotEmpty()
        }
    }

    private fun enterRequiredFields() {
        composeRule.onNodeWithTag(CustomerFormTags.NAME)
            .performScrollTo()
            .performTextInput("Amina Yusuf")
        composeRule.onNodeWithTag(CustomerFormTags.PAYMENT_NUMBER)
            .performScrollTo()
            .performTextInput("612345678")
        composeRule.onNodeWithTag(CustomerFormTags.RECHARGE_NUMBER)
            .performScrollTo()
            .performTextInput("717654321")
        composeRule.onNodeWithTag(CustomerFormTags.plan(PlanType.BULAAL))
            .performScrollTo()
            .performClick()
    }

    @Test
    fun savingWithoutRechargeNeverStartsRecharge() {
        var saved: CustomerEntity? = null
        var sentAmount: Double? = null
        showForm(onSave = { saved = it }, onSaveAndSend = { _, amount -> sentAmount = amount })

        enterRequiredFields()
        composeRule.onNodeWithTag(CustomerFormTags.SAVE).performClick()

        assertEquals("Amina Yusuf", saved?.name)
        assertEquals("612345678", saved?.payingNumber)
        assertEquals("717654321", saved?.rechargeNumber)
        assertEquals(PlanType.BULAAL, saved?.plan)
        assertNull(sentAmount)
        composeRule.onNodeWithText("Confirm recharge").assertDoesNotExist()
    }

    @Test
    fun secondPaymentNumberStaysHiddenUntilRequested() {
        showForm()

        composeRule.onNodeWithTag(CustomerFormTags.SECOND_PAYMENT_NUMBER).assertDoesNotExist()

        composeRule.onNodeWithTag(CustomerFormTags.ADD_SECOND_PAYMENT_NUMBER)
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithTag(CustomerFormTags.SECOND_PAYMENT_NUMBER)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun saveStaysDisabledUntilRequiredFieldsAreValid() {
        showForm()

        composeRule.onNodeWithTag(CustomerFormTags.SAVE).assertIsNotEnabled()

        composeRule.onNodeWithTag(CustomerFormTags.NAME)
            .performScrollTo()
            .performTextInput("Amina Yusuf")
        composeRule.onNodeWithTag(CustomerFormTags.SAVE).assertIsNotEnabled()

        composeRule.onNodeWithTag(CustomerFormTags.PAYMENT_NUMBER)
            .performScrollTo()
            .performTextInput("612345678")
        composeRule.onNodeWithTag(CustomerFormTags.SAVE).assertIsNotEnabled()

        composeRule.onNodeWithTag(CustomerFormTags.RECHARGE_NUMBER)
            .performScrollTo()
            .performTextInput("717654321")
        // Explicit plan selection is required before saving.
        composeRule.onNodeWithTag(CustomerFormTags.SAVE).assertIsNotEnabled()

        composeRule.onNodeWithTag(CustomerFormTags.plan(PlanType.BULAAL))
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag(CustomerFormTags.SAVE).assertIsEnabled()
    }

    @Test
    fun invalidPaymentNumberShowsHelperError() {
        showForm()

        composeRule.onNodeWithTag(CustomerFormTags.NAME)
            .performScrollTo()
            .performTextInput("Amina Yusuf")
        composeRule.onNodeWithTag(CustomerFormTags.PAYMENT_NUMBER)
            .performScrollTo()
            .performTextInput("abc")

        composeRule.onNodeWithText("Payment number must contain digits only.")
            .assertIsDisplayed()
        composeRule.onNodeWithTag(CustomerFormTags.SAVE).assertIsNotEnabled()
    }

    @Test
    fun invalidAmtelPrefixShowsHelperError() {
        showForm()

        composeRule.onNodeWithTag(CustomerFormTags.RECHARGE_NUMBER)
            .performScrollTo()
            .performTextInput("612345678")

        composeRule.onNodeWithText("Amtel recharge number must be 071xxxxxxx or 71xxxxxxx.")
            .assertIsDisplayed()
        composeRule.onNodeWithTag(CustomerFormTags.SAVE).assertIsNotEnabled()
    }

    @Test
    fun duplicatePaymentNumbersAreRejected() {
        showForm()

        composeRule.onNodeWithTag(CustomerFormTags.NAME)
            .performScrollTo()
            .performTextInput("Amina Yusuf")
        composeRule.onNodeWithTag(CustomerFormTags.PAYMENT_NUMBER)
            .performScrollTo()
            .performTextInput("612345678")
        composeRule.onNodeWithTag(CustomerFormTags.RECHARGE_NUMBER)
            .performScrollTo()
            .performTextInput("717654321")

        composeRule.onNodeWithTag(CustomerFormTags.ADD_SECOND_PAYMENT_NUMBER)
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag(CustomerFormTags.SECOND_PAYMENT_NUMBER)
            .performScrollTo()
            .performTextInput("612345678")

        composeRule.onNodeWithText("Payment numbers must be different.").assertIsDisplayed()
        composeRule.onNodeWithTag(CustomerFormTags.SAVE).assertIsNotEnabled()
    }

    @Test
    fun duplicateExistingPaymentNumberShowsInlineError() {
        showForm(onCheckPaymentNumberDuplicate = { _, _ -> true })

        composeRule.onNodeWithTag(CustomerFormTags.PAYMENT_NUMBER)
            .performScrollTo()
            .performTextInput("612345678")

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(
                "This number is already in use. Enter a different number."
            ).fetchSemanticsNodes(atLeastOneRootRequired = false)
                .isNotEmpty()
        }
        composeRule.onNodeWithText("This number is already in use. Enter a different number.")
            .assertIsDisplayed()
    }

    @Test
    fun duplicateExistingAmtelNumberShowsInlineError() {
        showForm(onCheckAmtelNumberDuplicate = { _, _ -> true })

        composeRule.onNodeWithTag(CustomerFormTags.RECHARGE_NUMBER)
            .performScrollTo()
            .performTextInput("0711234567")

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(
                "This number is already in use. Enter a different number."
            ).fetchSemanticsNodes(atLeastOneRootRequired = false)
                .isNotEmpty()
        }
        composeRule.onNodeWithText("This number is already in use. Enter a different number.")
            .assertIsDisplayed()
    }

    @Test
    fun rechargeRequiresConfirmationWithCustomerDetails() {
        var saved: CustomerEntity? = null
        var sentCustomer: CustomerEntity? = null
        var sentAmount: Double? = null
        showForm(
            onSave = { saved = it },
            onSaveAndSend = { customer, amount ->
                sentCustomer = customer
                sentAmount = amount
            }
        )

        enterRequiredFields()
        composeRule.onNodeWithTag(CustomerFormTags.RECHARGE_AFTER_SAVE)
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag(CustomerFormTags.bundle(1.0))
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithTag(CustomerFormTags.SAVE).performClick()

        // Nothing may be sent or saved before the confirmation step.
        assertNull(saved)
        assertNull(sentAmount)
        composeRule.onNodeWithText("Confirm recharge").assertIsDisplayed()
        composeRule.onNodeWithText("Amina Yusuf").assertIsDisplayed()
        composeRule.onNodeWithText("717654321").assertIsDisplayed()
        composeRule.onNodeWithText("Bulaal (*918#)").assertIsDisplayed()
        composeRule.onNodeWithText("\$1").assertIsDisplayed()

        composeRule.onNodeWithTag(CustomerFormTags.CONFIRM_SEND).performClick()

        assertEquals("Amina Yusuf", sentCustomer?.name)
        assertEquals(1.0, sentAmount ?: 0.0, 0.001)
    }

    @Test
    fun goingBackFromConfirmationDoesNotSendRecharge() {
        var sentAmount: Double? = null
        showForm(onSaveAndSend = { _, amount -> sentAmount = amount })

        enterRequiredFields()
        composeRule.onNodeWithTag(CustomerFormTags.RECHARGE_AFTER_SAVE)
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag(CustomerFormTags.bundle(1.0))
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag(CustomerFormTags.SAVE).performClick()

        composeRule.onNodeWithText("Go back").performClick()

        assertNull(sentAmount)
        composeRule.onNodeWithTag(CustomerFormTags.SAVE).assertIsDisplayed()
    }
}
