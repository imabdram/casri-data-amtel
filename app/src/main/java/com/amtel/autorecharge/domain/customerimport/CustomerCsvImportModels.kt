package com.amtel.autorecharge.domain.customerimport

import com.amtel.autorecharge.domain.model.PlanType

/** A CSV row that passed every check and can be inserted as a customer. */
data class CsvCustomerCandidate(
    val lineNumber: Int,
    val name: String,
    val payingNumber: String,
    val payingNumber2: String?,
    val rechargeNumber: String,
    val plan: PlanType,
    val enabled: Boolean,
    val debtAmount: Double = 0.0
)

enum class CsvIssueReason {
    DUPLICATE_IN_FILE,
    NUMBER_ALREADY_EXISTS,
    MISSING_NAME,
    MISSING_PAYING_NUMBER,
    MISSING_RECHARGE_NUMBER,
    INVALID_PAYING_NUMBER,
    INVALID_PAYING_NUMBER_2,
    INVALID_RECHARGE_NUMBER,
    DUPLICATE_NUMBERS_IN_ROW,
    INVALID_PLAN,
    INVALID_ENABLED,
    INVALID_DEBT_AMOUNT
}

/** A row that was skipped or rejected, with enough context to explain why. */
data class CsvRowIssue(
    val lineNumber: Int,
    val name: String?,
    val reason: CsvIssueReason,
    /** Raw value, normalized number, or validator message, depending on [reason]. */
    val detail: String? = null,
    /** Earlier CSV line that already used the same number, for [CsvIssueReason.DUPLICATE_IN_FILE]. */
    val relatedLine: Int? = null,
    /** Name of the existing customer that owns the number, for [CsvIssueReason.NUMBER_ALREADY_EXISTS]. */
    val existingOwner: String? = null
)

data class CustomerCsvPreview(
    val validRows: List<CsvCustomerCandidate>,
    val skippedRows: List<CsvRowIssue>,
    val invalidRows: List<CsvRowIssue>
) {
    val totalRows: Int get() = validRows.size + skippedRows.size + invalidRows.size
}

enum class CsvFileError {
    EMPTY_FILE,
    MISSING_REQUIRED_COLUMNS,
    MALFORMED_CSV,
    UNREADABLE_FILE
}

sealed interface CustomerCsvParseResult {
    data class Success(val preview: CustomerCsvPreview) : CustomerCsvParseResult
    data class Failure(
        val error: CsvFileError,
        val line: Int? = null,
        val detail: String? = null
    ) : CustomerCsvParseResult
}

data class CustomerCsvImportResult(
    val imported: Int,
    val skipped: Int
)
