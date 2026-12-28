package com.amtel.autorecharge.domain.customerimport

import com.amtel.autorecharge.domain.csv.CsvParser
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.ussd.CustomerNumberRules
import com.amtel.autorecharge.domain.ussd.PhoneNormalizer

/**
 * Parses and classifies customer CSV rows without touching storage.
 *
 * [existingNumbers] maps a normalized phone number to the name of the customer that owns it, so
 * conflicting rows can be skipped instead of overwriting an existing customer.
 */
object CustomerCsvImporter {

    const val COLUMN_NAME = "name"
    const val COLUMN_PAYING_NUMBER = "paying_number"
    const val COLUMN_PAYING_NUMBER_2 = "paying_number2"
    const val COLUMN_RECHARGE_NUMBER = "recharge_number"
    const val COLUMN_PLAN = "plan"
    const val COLUMN_ENABLED = "enabled"
    const val COLUMN_DEBT_AMOUNT = "debt_amount"

    private val REQUIRED_COLUMNS = listOf(
        COLUMN_NAME,
        COLUMN_PAYING_NUMBER,
        COLUMN_RECHARGE_NUMBER,
        COLUMN_PLAN
    )

    fun parse(
        text: String,
        existingNumbers: Map<String, String> = emptyMap()
    ): CustomerCsvParseResult {
        val rows = when (val parsed = CsvParser.parse(text)) {
            is CsvParser.ParseResult.Failure -> return CustomerCsvParseResult.Failure(
                error = CsvFileError.MALFORMED_CSV,
                line = parsed.line,
                detail = parsed.message
            )
            is CsvParser.ParseResult.Success -> parsed.rows
        }
        if (rows.isEmpty()) return CustomerCsvParseResult.Failure(CsvFileError.EMPTY_FILE)

        val header = rows.first().values
            .mapIndexed { index, value -> normalizeHeader(value) to index }
            .toMap()
        val missing = REQUIRED_COLUMNS.filter { it !in header }
        if (missing.isNotEmpty()) {
            return CustomerCsvParseResult.Failure(
                error = CsvFileError.MISSING_REQUIRED_COLUMNS,
                detail = missing.joinToString(", ")
            )
        }

        val valid = mutableListOf<CsvCustomerCandidate>()
        val skipped = mutableListOf<CsvRowIssue>()
        val invalid = mutableListOf<CsvRowIssue>()
        val seenNumbers = mutableMapOf<String, Int>()

        rows.drop(1).forEach { row ->
            if (row.values.all { it.isBlank() }) return@forEach

            fun value(column: String): String =
                header[column]?.let { row.values.getOrNull(it) }?.trim().orEmpty()

            val name = value(COLUMN_NAME)
            val payingRaw = value(COLUMN_PAYING_NUMBER)
            val paying2Raw = value(COLUMN_PAYING_NUMBER_2)
            val rechargeRaw = value(COLUMN_RECHARGE_NUMBER)
            val planRaw = value(COLUMN_PLAN)
            val enabledRaw = value(COLUMN_ENABLED)
            val debtRaw = value(COLUMN_DEBT_AMOUNT)

            fun reject(reason: CsvIssueReason, detail: String? = null) {
                invalid.add(
                    CsvRowIssue(
                        lineNumber = row.lineNumber,
                        name = name.takeIf { it.isNotBlank() },
                        reason = reason,
                        detail = detail
                    )
                )
            }

            if (name.isBlank()) {
                reject(CsvIssueReason.MISSING_NAME)
                return@forEach
            }
            if (payingRaw.isBlank()) {
                reject(CsvIssueReason.MISSING_PAYING_NUMBER)
                return@forEach
            }
            if (rechargeRaw.isBlank()) {
                reject(CsvIssueReason.MISSING_RECHARGE_NUMBER)
                return@forEach
            }

            val payingError = CustomerNumberRules.paymentNumberError(payingRaw)
            if (payingError != null) {
                reject(CsvIssueReason.INVALID_PAYING_NUMBER, payingError)
                return@forEach
            }
            val paying2Error = paying2Raw
                .takeIf { it.isNotBlank() }
                ?.let(CustomerNumberRules::paymentNumberError)
            if (paying2Error != null) {
                reject(CsvIssueReason.INVALID_PAYING_NUMBER_2, paying2Error)
                return@forEach
            }
            val rechargeError = CustomerNumberRules.rechargeNumberError(rechargeRaw)
            if (rechargeError != null) {
                reject(CsvIssueReason.INVALID_RECHARGE_NUMBER, rechargeError)
                return@forEach
            }

            val paying = PhoneNormalizer.normalize(payingRaw)
            val paying2 = paying2Raw.takeIf { it.isNotBlank() }?.let(PhoneNormalizer::normalize)
            val recharge = PhoneNormalizer.normalize(rechargeRaw)
            val allNumbers = listOfNotNull(paying, paying2, recharge)
            val samePrimaryPaymentAndAmtel = paying == recharge && paying.startsWith("71")
            val hasOtherDuplicate = allNumbers.distinct().size != allNumbers.size &&
                !(samePrimaryPaymentAndAmtel && paying2 != paying && paying2 != recharge)
            if (hasOtherDuplicate) {
                reject(CsvIssueReason.DUPLICATE_NUMBERS_IN_ROW)
                return@forEach
            }

            val plan = parsePlan(planRaw)
            if (plan == null) {
                reject(CsvIssueReason.INVALID_PLAN, planRaw)
                return@forEach
            }

            val enabled = parseEnabled(enabledRaw)
            if (enabled == null) {
                reject(CsvIssueReason.INVALID_ENABLED, enabledRaw)
                return@forEach
            }

            val debtAmount = parseDebtAmount(debtRaw)
            if (debtAmount == null) {
                reject(CsvIssueReason.INVALID_DEBT_AMOUNT, debtRaw)
                return@forEach
            }

            val duplicate = allNumbers.firstNotNullOfOrNull { number ->
                seenNumbers[number]?.let { number to it }
            }
            if (duplicate != null) {
                skipped.add(
                    CsvRowIssue(
                        lineNumber = row.lineNumber,
                        name = name,
                        reason = CsvIssueReason.DUPLICATE_IN_FILE,
                        detail = duplicate.first,
                        relatedLine = duplicate.second
                    )
                )
                return@forEach
            }

            val existing = allNumbers.firstNotNullOfOrNull { number ->
                existingNumbers[number]?.let { number to it }
            }
            if (existing != null) {
                skipped.add(
                    CsvRowIssue(
                        lineNumber = row.lineNumber,
                        name = name,
                        reason = CsvIssueReason.NUMBER_ALREADY_EXISTS,
                        detail = existing.first,
                        existingOwner = existing.second
                    )
                )
                allNumbers.forEach { seenNumbers.putIfAbsent(it, row.lineNumber) }
                return@forEach
            }

            allNumbers.forEach { seenNumbers[it] = row.lineNumber }
            valid.add(
                CsvCustomerCandidate(
                    lineNumber = row.lineNumber,
                    name = name,
                    payingNumber = paying,
                    payingNumber2 = paying2,
                    rechargeNumber = recharge,
                    plan = plan,
                    enabled = enabled,
                    debtAmount = debtAmount
                )
            )
        }

        return CustomerCsvParseResult.Success(
            CustomerCsvPreview(
                validRows = valid,
                skippedRows = skipped,
                invalidRows = invalid
            )
        )
    }

    private fun normalizeHeader(value: String): String =
        value.trim().lowercase().replace(' ', '_')

    /**
     * Accepts enum names, user-friendly display names, and USSD codes, case-insensitively:
     * `BULAAL`, `Bulaal Lite`, `Tanaad Zone 1`, `*919#`, `970`, ...
     */
    fun parsePlan(raw: String): PlanType? {
        val key = raw.trim().lowercase()
            .replace('_', ' ')
            .replace('-', ' ')
            .replace("*", "")
            .replace("#", "")
            .replace(Regex("\\s+"), " ")
        return when (key) {
            "bulaal", "918" -> PlanType.BULAAL
            "bulaal lite", "919" -> PlanType.BULAAL_LITE
            "tanaad zone 1", "914" -> PlanType.TANAAD_ZONE_1
            "tanaad zone 2", "970" -> PlanType.TANAAD_ZONE_2
            else -> null
        }
    }

    /** Blank means enabled. Returns null when the value is present but not a known boolean. */
    fun parseEnabled(raw: String): Boolean? = when (raw.trim().lowercase()) {
        "", "true", "yes", "1", "enabled" -> true
        "false", "no", "0", "disabled" -> false
        else -> null
    }

    /** Blank means no debt. Returns null when value is present but invalid/negative. */
    fun parseDebtAmount(raw: String): Double? {
        val trimmed = raw.trim().removePrefix("$")
        if (trimmed.isBlank()) return 0.0
        val value = trimmed.toDoubleOrNull() ?: return null
        return if (value in 0.0..1_000_000.0) value else null
    }
}
