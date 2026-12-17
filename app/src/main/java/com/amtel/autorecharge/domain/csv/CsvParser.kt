package com.amtel.autorecharge.domain.csv

/**
 * Minimal RFC 4180-style CSV reader.
 *
 * Supports comma-separated fields, quoted values (including commas, newlines and escaped `""`
 * quotes inside quotes), LF/CRLF line endings, and an optional UTF-8 BOM. Blank lines are ignored.
 */
object CsvParser {

    data class Row(val lineNumber: Int, val values: List<String>)

    sealed interface ParseResult {
        data class Success(val rows: List<Row>) : ParseResult
        data class Failure(val line: Int, val message: String) : ParseResult
    }

    fun parse(text: String): ParseResult {
        val source = text.removePrefix("\uFEFF")
        if (source.isBlank()) return ParseResult.Success(emptyList())

        val rows = mutableListOf<Row>()
        var values = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var afterQuote = false
        var line = 1
        var rowLine = 1
        var index = 0

        fun finishField() {
            values.add(field.toString())
            field.clear()
            afterQuote = false
        }

        fun finishRow() {
            finishField()
            if (values.any { it.isNotBlank() }) rows.add(Row(rowLine, values.toList()))
            values = mutableListOf()
        }

        while (index < source.length) {
            val char = source[index]

            if (inQuotes) {
                when {
                    char == '"' && index + 1 < source.length && source[index + 1] == '"' -> {
                        field.append('"')
                        index += 2
                    }
                    char == '"' -> {
                        inQuotes = false
                        afterQuote = true
                        index++
                    }
                    else -> {
                        if (char == '\n') line++
                        field.append(char)
                        index++
                    }
                }
                continue
            }

            if (afterQuote) {
                when (char) {
                    ',' -> {
                        finishField()
                        index++
                    }
                    '\n' -> {
                        finishRow()
                        line++
                        rowLine = line
                        index++
                    }
                    '\r' -> {
                        finishRow()
                        if (index + 1 < source.length && source[index + 1] == '\n') index++
                        line++
                        rowLine = line
                        index++
                    }
                    ' ', '\t' -> index++
                    else -> return ParseResult.Failure(
                        line,
                        "Unexpected character after a closing quote"
                    )
                }
                continue
            }

            when (char) {
                '"' -> {
                    if (field.isEmpty()) {
                        inQuotes = true
                        index++
                    } else {
                        return ParseResult.Failure(line, "Quote inside an unquoted field")
                    }
                }
                ',' -> {
                    finishField()
                    index++
                }
                '\n' -> {
                    finishRow()
                    line++
                    rowLine = line
                    index++
                }
                '\r' -> {
                    finishRow()
                    if (index + 1 < source.length && source[index + 1] == '\n') index++
                    line++
                    rowLine = line
                    index++
                }
                else -> {
                    field.append(char)
                    index++
                }
            }
        }

        if (inQuotes) return ParseResult.Failure(line, "Unterminated quoted field")
        if (field.isNotEmpty() || values.isNotEmpty() || afterQuote) finishRow()

        return ParseResult.Success(rows)
    }
}
