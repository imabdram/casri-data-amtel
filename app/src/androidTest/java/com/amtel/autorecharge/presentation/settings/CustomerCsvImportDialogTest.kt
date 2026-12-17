package com.amtel.autorecharge.presentation.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.amtel.autorecharge.domain.customerimport.CsvCustomerCandidate
import com.amtel.autorecharge.domain.customerimport.CsvIssueReason
import com.amtel.autorecharge.domain.customerimport.CsvRowIssue
import com.amtel.autorecharge.domain.customerimport.CustomerCsvImportResult
import com.amtel.autorecharge.domain.customerimport.CustomerCsvPreview
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.presentation.theme.CasriDataAmtelTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compose coverage for the CSV import preview dialog. Uses in-memory sample rows only; no file,
 * database, or USSD access.
 */
@RunWith(AndroidJUnit4::class)
class CustomerCsvImportDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val samplePreview = CustomerCsvPreview(
        validRows = listOf(
            CsvCustomerCandidate(
                lineNumber = 2,
                name = "Amina",
                payingNumber = "612345678",
                payingNumber2 = null,
                rechargeNumber = "717654321",
                plan = PlanType.BULAAL,
                enabled = true
            )
        ),
        skippedRows = listOf(
            CsvRowIssue(
                lineNumber = 3,
                name = "Dup",
                reason = CsvIssueReason.DUPLICATE_IN_FILE,
                detail = "612345678",
                relatedLine = 2
            )
        ),
        invalidRows = listOf(
            CsvRowIssue(
                lineNumber = 4,
                name = "Bad",
                reason = CsvIssueReason.INVALID_PLAN,
                detail = "VIP"
            )
        )
    )

    private fun show(
        previewRows: CustomerCsvPreview? = samplePreview,
        result: CustomerCsvImportResult? = null,
        onConfirm: () -> Unit = {},
        onDismiss: () -> Unit = {}
    ) {
        composeRule.setContent {
            CasriDataAmtelTheme {
                CustomerCsvImportDialog(
                    loading = false,
                    preview = previewRows,
                    fileError = null,
                    importing = false,
                    result = result,
                    onConfirm = onConfirm,
                    onDismiss = onDismiss
                )
            }
        }
    }

    @Test
    fun previewShowsSummarySectionsAndConfirmAction() {
        show()

        composeRule.onNodeWithTag(CsvImportTags.SUMMARY)
            .assertTextContains("1 ready", substring = true)
        composeRule.onNodeWithTag(CsvImportTags.VALID_SECTION).assertIsDisplayed()
        composeRule.onNodeWithTag(CsvImportTags.SKIPPED_SECTION).assertIsDisplayed()
        composeRule.onNodeWithTag(CsvImportTags.INVALID_SECTION).assertIsDisplayed()
        composeRule.onNodeWithTag(CsvImportTags.CONFIRM).assertIsDisplayed()
    }

    @Test
    fun confirmingInvokesImport() {
        var confirmed = false
        show(onConfirm = { confirmed = true })

        composeRule.onNodeWithTag(CsvImportTags.CONFIRM).performClick()

        composeRule.runOnIdle { assertTrue(confirmed) }
    }

    @Test
    fun cancellingDismissesWithoutImporting() {
        var dismissed = false
        var confirmed = false
        show(onConfirm = { confirmed = true }, onDismiss = { dismissed = true })

        composeRule.onNodeWithTag(CsvImportTags.CANCEL).performClick()

        composeRule.runOnIdle {
            assertTrue(dismissed)
            assertFalse(confirmed)
        }
    }

    @Test
    fun resultSummaryIsShownAndCanBeClosed() {
        var dismissed = false
        show(
            previewRows = null,
            result = CustomerCsvImportResult(imported = 2, skipped = 1),
            onDismiss = { dismissed = true }
        )

        composeRule.onNodeWithTag(CsvImportTags.RESULT)
            .assertTextContains("Imported 2 customers and skipped 1.")
        composeRule.onNodeWithTag(CsvImportTags.CLOSE).performClick()

        composeRule.runOnIdle { assertTrue(dismissed) }
    }
}
