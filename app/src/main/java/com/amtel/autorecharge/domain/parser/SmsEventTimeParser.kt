package com.amtel.autorecharge.domain.parser

import java.text.SimpleDateFormat
import java.util.Locale

object SmsEventTimeParser {
    fun parse(body: String): Long? {
        val candidates = listOf(
            Regex("""(\d{2}/\d{2}/\d{2} \d{2}:\d{2}:\d{2})""") to "dd/MM/yy HH:mm:ss",
            Regex("""(\d{2}/\d{2}/\d{4} \d{2}:\d{2}:\d{2})""") to "dd/MM/yyyy HH:mm:ss",
            Regex("""(\d{2}/\d{2}/\d{2} \d{2}:\d{2})""") to "dd/MM/yy HH:mm",
            Regex("""On\s+(\d{1,2} [A-Za-z]{3} \d{4} at \d{1,2}:\d{2}(?:AM|PM))""") to "d MMM yyyy 'at' h:mma",
            Regex("""on\s+(\d{2}/\d{2}/\d{4} at \d{2}:\d{2}:\d{2})""", RegexOption.IGNORE_CASE) to "dd/MM/yyyy 'at' HH:mm:ss",
            Regex("""on\s+(\d{2}-\d{2}-\d{4} at \d{2}:\d{2}:\d{2})""") to "dd-MM-yyyy 'at' HH:mm:ss"
        )
        for ((regex, format) in candidates) {
            val value = regex.find(body)?.groupValues?.getOrNull(1) ?: continue
            runCatching {
                return SimpleDateFormat(format, Locale.US).apply { isLenient = false }.parse(value)?.time
            }
        }
        return null
    }
}
