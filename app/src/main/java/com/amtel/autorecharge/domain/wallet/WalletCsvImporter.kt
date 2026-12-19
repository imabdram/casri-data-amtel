package com.amtel.autorecharge.domain.wallet

import com.amtel.autorecharge.domain.csv.CsvParser
import com.amtel.autorecharge.domain.ussd.PhoneNormalizer
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Imports a wallet statement exported as CSV, replays it in timestamp order through the
 * [BalanceEngine], and returns the final authoritative balance.
 *
 * Expected header (aliases in parentheses):
 * `timestamp` (`time`, `date`, `datetime`), `type` (`direction`), `amount` (`value`),
 * `balance` (`reported_balance`), `counterparty` (`name`, `sender`, `merchant`),
 * `phone` (`number`), `merchant_code`, `raw_sms` (`sms`, `message`, `body`).
 *
 * A row may carry either the original `raw_sms`, structured columns, or both. When `raw_sms` is
 * present it is parsed by the provider parser and the CSV timestamp/balance only fill gaps.
 * Identical rows collapse into one transaction, so re-importing the same export is idempotent.
 */
class WalletCsvImporter(
    private val parserRegistry: WalletParserRegistry =
        WalletParserRegistry(listOf(MycashWalletSmsParser())),
    private val balanceEngine: BalanceEngine = BalanceEngine()
) {

    data class RowIssue(val lineNumber: Int, val reason: String)

    data class Result(
        val transactions: List<WalletTransaction>,
        val balance: BalanceState,
        val skippedRows: List<RowIssue> = emptyList(),
        val duplicateRows: Int = 0
    )

    fun import(csv: String, provider: String = "MYCASH"): Result {
        val parsed = CsvParser.parse(csv)
        if (parsed is CsvParser.ParseResult.Failure) {
            return Result(
                transactions = emptyList(),
                balance = BalanceState(),
                skippedRows = listOf(RowIssue(parsed.line, parsed.message))
            )
        }
        val rows = (parsed as CsvParser.ParseResult.Success).rows
        if (rows.isEmpty()) return Result(emptyList(), BalanceState())

        val header = Header(rows.first().values)
        if (header.timestamp == null) {
            return Result(
                emptyList(),
                BalanceState(),
                listOf(RowIssue(rows.first().lineNumber, "Missing timestamp column"))
            )
        }
        if (header.rawSms == null && (header.type == null || header.amount == null)) {
            return Result(
                emptyList(),
                BalanceState(),
                listOf(RowIssue(rows.first().lineNumber, "Need raw_sms or type+amount columns"))
            )
        }

        val issues = mutableListOf<RowIssue>()
        val transactions = rows.drop(1).mapNotNull { row ->
            rowToTransaction(row, header, provider, issues)
        }

        // Messages commonly arrive out of order; replay by provider timestamp so the final
        // reported balance is the newest one, not the last row in the file.
        val ordered = transactions.sortedBy { it.smsTimestamp ?: Long.MAX_VALUE }
        val seen = HashSet<String>(ordered.size)
        val unique = ordered.filter { seen.add(it.id) }

        return Result(
            transactions = unique,
            balance = balanceEngine.applyAll(unique),
            skippedRows = issues,
            duplicateRows = ordered.size - unique.size
        )
    }

    private fun rowToTransaction(
        row: CsvParser.Row,
        header: Header,
        provider: String,
        issues: MutableList<RowIssue>
    ): WalletTransaction? {
        val timestampText = header.value(row, header.timestamp)
        val csvTimestamp = WalletCsvTime.parse(timestampText)
        val csvBalance = header.value(row, header.balance).toDoubleOrNull()
        val rawSms = header.value(row, header.rawSms)

        if (rawSms.isNotEmpty()) {
            return when (val parsed = parserRegistry.parse(rawSms)) {
                is WalletSmsParseResult.Transaction -> {
                    val base = parsed.transaction
                    val timestamp = csvTimestamp ?: base.smsTimestamp
                    base.copy(
                        id = WalletTransactionId.forSms(base.provider, rawSms, timestamp),
                        smsTimestamp = timestamp,
                        reportedBalance = csvBalance ?: base.reportedBalance
                    )
                }

                else -> {
                    issues += RowIssue(row.lineNumber, "No transaction found in raw_sms")
                    null
                }
            }
        }

        if (timestampText.isNotBlank() && csvTimestamp == null) {
            issues += RowIssue(row.lineNumber, "Unreadable timestamp: $timestampText")
            return null
        }
        if (csvTimestamp == null) {
            issues += RowIssue(row.lineNumber, "Missing timestamp")
            return null
        }

        val type = WalletTransactionType.fromCsv(header.value(row, header.type))
        val amount = header.value(row, header.amount).toDoubleOrNull()
        if (amount == null && csvBalance == null) {
            issues += RowIssue(row.lineNumber, "Missing amount and balance")
            return null
        }
        if (type == null && csvBalance == null) {
            issues += RowIssue(row.lineNumber, "Missing transaction type")
            return null
        }
        if (amount != null && amount < 0.0) {
            issues += RowIssue(
                row.lineNumber,
                "Amount must be positive; use the type column for direction"
            )
            return null
        }

        val resolvedType = type ?: WalletTransactionType.UNKNOWN
        val resolvedAmount = amount ?: 0.0
        return WalletTransaction(
            id = WalletTransactionId.forFields(
                provider,
                resolvedType.name,
                resolvedAmount,
                csvTimestamp,
                csvBalance
            ),
            provider = provider,
            type = resolvedType,
            amount = resolvedAmount,
            counterparty = header.value(row, header.counterparty).takeIf { it.isNotEmpty() },
            phone = PhoneNormalizer.normalize(header.value(row, header.phone))
                .takeIf { it.isNotEmpty() },
            merchantCode = header.value(row, header.merchantCode).takeIf { it.isNotEmpty() },
            smsTimestamp = csvTimestamp,
            reportedBalance = csvBalance
        )
    }

    private class Header(values: List<String>) {
        private val columns = values.mapIndexed { index, value ->
            value.trim().lowercase() to index
        }.toMap()

        val timestamp = index("timestamp", "time", "date", "datetime", "sms_timestamp")
        val type = index("type", "direction", "kind")
        val amount = index("amount", "value")
        val balance = index("balance", "reported_balance", "haraaga")
        val counterparty = index("counterparty", "name", "sender", "merchant")
        val phone = index("phone", "number", "payer_number")
        val merchantCode = index("merchant_code", "code")
        val rawSms = index("raw_sms", "sms", "message", "body")

        fun value(row: CsvParser.Row, index: Int?): String =
            index?.let { row.values.getOrNull(it) }?.trim().orEmpty()

        private fun index(vararg names: String): Int? =
            names.firstNotNullOfOrNull { columns[it] }
    }
}

/** Timestamp reader for exported statements: epoch seconds/millis or common date strings. */
object WalletCsvTime {
    private val spaceDateTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)

    fun parse(value: String): Long? {
        val text = value.trim()
        if (text.isEmpty()) return null

        text.toLongOrNull()?.let { number ->
            return when {
                number >= 100_000_000_000L -> number
                number >= 1_000_000_000L -> number * 1000
                else -> null
            }
        }
        return runCatching { Instant.parse(text).toEpochMilli() }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(text).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching {
                LocalDateTime.parse(text).atZone(WalletSmsTime.EAT).toInstant().toEpochMilli()
            }.getOrNull()
            ?: runCatching {
                LocalDateTime.parse(text, spaceDateTime)
                    .atZone(WalletSmsTime.EAT).toInstant().toEpochMilli()
            }.getOrNull()
    }
}
