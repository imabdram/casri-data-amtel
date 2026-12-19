package com.amtel.autorecharge.domain.wallet

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Parses the date format used by Somali money providers, for example
 * `On 19 Dec 2026 at 08:41PM`. The wallet is operated in East Africa Time, so a message without
 * an explicit zone is interpreted as EAT regardless of the phone's current timezone.
 */
object WalletSmsTime {

    val EAT: ZoneId = ZoneId.of("Africa/Nairobi")

    private val somaliDateTime =
        DateTimeFormatter.ofPattern("d MMM yyyy 'at' h:mma", Locale.US)

    private val somaliPattern = Regex(
        """On\s+(\d{1,2}\s+[A-Za-z]{3}\s+\d{4}\s+at\s+\d{1,2}:\d{2}\s*(?:AM|PM))""",
        RegexOption.IGNORE_CASE
    )

    fun parseSomaliDateTime(body: String): Long? {
        val value = somaliPattern.find(body)?.groupValues?.get(1) ?: return null
        val cleaned = value.trim().replace(Regex("\\s+"), " ")
        return runCatching {
            LocalDateTime.parse(cleaned, somaliDateTime)
                .atZone(EAT)
                .toInstant()
                .toEpochMilli()
        }.getOrNull()
    }
}
