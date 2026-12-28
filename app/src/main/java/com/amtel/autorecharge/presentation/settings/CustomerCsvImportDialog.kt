package com.amtel.autorecharge.presentation.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.amtel.autorecharge.R
import com.amtel.autorecharge.domain.customerimport.CsvCustomerCandidate
import com.amtel.autorecharge.domain.customerimport.CsvFileError
import com.amtel.autorecharge.domain.customerimport.CsvIssueReason
import com.amtel.autorecharge.domain.customerimport.CsvRowIssue
import com.amtel.autorecharge.domain.customerimport.CustomerCsvImportResult
import com.amtel.autorecharge.domain.customerimport.CustomerCsvParseResult
import com.amtel.autorecharge.domain.customerimport.CustomerCsvPreview
import com.amtel.autorecharge.presentation.components.CasriPrimaryButton
import com.amtel.autorecharge.presentation.components.CasriSecondaryButton
import com.amtel.autorecharge.presentation.format.displayName

object CsvImportTags {
    const val DIALOG = "csv_import_dialog"
    const val SUMMARY = "csv_import_summary"
    const val CONFIRM = "csv_import_confirm"
    const val CANCEL = "csv_import_cancel"
    const val CLOSE = "csv_import_close"
    const val VALID_SECTION = "csv_import_valid_section"
    const val SKIPPED_SECTION = "csv_import_skipped_section"
    const val INVALID_SECTION = "csv_import_invalid_section"
    const val RESULT = "csv_import_result"
}

/**
 * Preview / confirmation sheet for a customer CSV import. It renders plain data and callbacks so
 * it can be tested without a ViewModel or database.
 */
@Composable
fun CustomerCsvImportDialog(
    loading: Boolean,
    preview: CustomerCsvPreview?,
    fileError: CustomerCsvParseResult.Failure?,
    importing: Boolean,
    result: CustomerCsvImportResult?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = { if (!importing) onDismiss() }) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(CsvImportTags.DIALOG),
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = stringResource(
                        if (result != null) R.string.csv_import_result_title
                        else R.string.csv_import_title
                    ),
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(Modifier.height(12.dp))

                when {
                    loading -> LoadingContent()
                    fileError != null -> FileErrorContent(fileError)
                    result != null -> ResultContent(result)
                    preview != null -> PreviewContent(preview)
                }

                Spacer(Modifier.height(16.dp))
                ActionRow(
                    preview = preview,
                    importing = importing,
                    hasResult = result != null,
                    onConfirm = onConfirm,
                    onDismiss = onDismiss
                )
            }
        }
    }
}

@Composable
private fun LoadingContent() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.csv_import_loading),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun FileErrorContent(failure: CustomerCsvParseResult.Failure) {
    Text(
        text = fileErrorText(failure),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error
    )
}

@Composable
private fun ResultContent(result: CustomerCsvImportResult) {
    Text(
        text = stringResource(R.string.csv_import_result_summary, result.imported, result.skipped),
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.testTag(CsvImportTags.RESULT)
    )
}

@Composable
private fun PreviewContent(preview: CustomerCsvPreview) {
    Text(
        text = stringResource(R.string.csv_import_description),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = stringResource(
            R.string.csv_import_summary,
            preview.validRows.size,
            preview.skippedRows.size,
            preview.invalidRows.size
        ),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.testTag(CsvImportTags.SUMMARY)
    )
    if (preview.totalRows == 0) return

    Spacer(Modifier.height(8.dp))
    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
        if (preview.validRows.isNotEmpty()) {
            item {
                SectionHeader(
                    text = stringResource(R.string.csv_import_section_valid),
                    tag = CsvImportTags.VALID_SECTION
                )
            }
            items(preview.validRows) { row ->
                CandidateRow(row)
            }
        }
        if (preview.skippedRows.isNotEmpty()) {
            item {
                SectionHeader(
                    text = stringResource(R.string.csv_import_section_skipped),
                    tag = CsvImportTags.SKIPPED_SECTION
                )
            }
            items(preview.skippedRows) { issue ->
                IssueRow(issue)
            }
        }
        if (preview.invalidRows.isNotEmpty()) {
            item {
                SectionHeader(
                    text = stringResource(R.string.csv_import_section_invalid),
                    tag = CsvImportTags.INVALID_SECTION
                )
            }
            items(preview.invalidRows) { issue ->
                IssueRow(issue)
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String, tag: String) {
    Column(modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag(tag)
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    }
}

@Composable
private fun CandidateRow(row: CsvCustomerCandidate) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            text = if (row.payingNumber2 != null) {
                stringResource(
                    R.string.csv_import_valid_row_secondary,
                    row.name,
                    row.plan.displayName(),
                    row.rechargeNumber,
                    row.payingNumber2
                )
            } else {
                stringResource(
                    R.string.csv_import_valid_row,
                    row.name,
                    row.plan.displayName(),
                    row.rechargeNumber
                )
            },
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            text = stringResource(R.string.csv_import_line, row.lineNumber),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun IssueRow(issue: CsvRowIssue) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            text = issueText(issue),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error
        )
        Text(
            text = listOfNotNull(
                stringResource(R.string.csv_import_line, issue.lineNumber),
                issue.name?.takeIf { it.isNotBlank() }
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ActionRow(
    preview: CustomerCsvPreview?,
    importing: Boolean,
    hasResult: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        if (preview != null && !hasResult) {
            CasriSecondaryButton(
                text = stringResource(R.string.common_cancel),
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .testTag(CsvImportTags.CANCEL),
                enabled = !importing
            )
            Spacer(Modifier.width(12.dp))
            CasriPrimaryButton(
                text = if (importing) {
                    stringResource(R.string.csv_import_importing)
                } else {
                    stringResource(R.string.csv_import_confirm, preview.validRows.size)
                },
                onClick = onConfirm,
                modifier = Modifier
                    .weight(1f)
                    .testTag(CsvImportTags.CONFIRM),
                enabled = !importing && preview.validRows.isNotEmpty()
            )
        } else {
            CasriSecondaryButton(
                text = stringResource(R.string.csv_import_close),
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(CsvImportTags.CLOSE)
            )
        }
    }
}

@Composable
private fun fileErrorText(failure: CustomerCsvParseResult.Failure): String = when (failure.error) {
    CsvFileError.EMPTY_FILE -> stringResource(R.string.csv_import_error_empty)
    CsvFileError.MISSING_REQUIRED_COLUMNS -> stringResource(
        R.string.csv_import_error_missing_columns,
        failure.detail.orEmpty()
    )
    CsvFileError.MALFORMED_CSV -> {
        val location = failure.line
            ?.let { stringResource(R.string.csv_import_error_malformed_at_line, it) }
            .orEmpty()
        stringResource(R.string.csv_import_error_malformed, location)
    }
    CsvFileError.UNREADABLE_FILE -> stringResource(R.string.csv_import_error_unreadable)
}

@Composable
private fun issueText(issue: CsvRowIssue): String = when (issue.reason) {
    CsvIssueReason.DUPLICATE_IN_FILE -> stringResource(
        R.string.csv_import_reason_duplicate_in_file,
        issue.detail.orEmpty(),
        issue.relatedLine ?: 0
    )
    CsvIssueReason.NUMBER_ALREADY_EXISTS -> if (issue.existingOwner != null) {
        stringResource(
            R.string.csv_import_reason_existing,
            issue.detail.orEmpty(),
            issue.existingOwner
        )
    } else {
        stringResource(R.string.csv_import_reason_existing_unknown, issue.detail.orEmpty())
    }
    CsvIssueReason.MISSING_NAME -> stringResource(R.string.csv_import_reason_missing_name)
    CsvIssueReason.MISSING_PAYING_NUMBER -> stringResource(R.string.csv_import_reason_missing_paying)
    CsvIssueReason.MISSING_RECHARGE_NUMBER -> stringResource(R.string.csv_import_reason_missing_recharge)
    CsvIssueReason.INVALID_PAYING_NUMBER,
    CsvIssueReason.INVALID_PAYING_NUMBER_2,
    CsvIssueReason.INVALID_RECHARGE_NUMBER -> issue.detail
        ?: stringResource(R.string.csv_import_reason_unknown)
    CsvIssueReason.DUPLICATE_NUMBERS_IN_ROW -> stringResource(R.string.csv_import_reason_duplicate_numbers)
    CsvIssueReason.INVALID_PLAN -> stringResource(
        R.string.csv_import_reason_invalid_plan,
        issue.detail.orEmpty()
    )
    CsvIssueReason.INVALID_ENABLED -> stringResource(
        R.string.csv_import_reason_invalid_enabled,
        issue.detail.orEmpty()
    )
    CsvIssueReason.INVALID_DEBT_AMOUNT -> "Invalid debt amount: ${issue.detail.orEmpty()}"
}
