package com.amtel.autorecharge.domain.ussd

/** What a silent USSD response tells us about the request. */
enum class UssdResponseKind {
    /** The request looks completed. */
    COMPLETED,

    /** The network asked for another step (a menu or a prompt), so nothing is confirmed. */
    INTERACTIVE_PROMPT,

    /** The network rejected the request. */
    ERROR
}

/**
 * Classifies the text returned by a silent USSD request. A menu or error text must never be
 * treated as a completed recharge just because the callback fired.
 */
object UssdResponseClassifier {

    private val promptPatterns = listOf(
        // Menu lines such as "1. Buy bundle" or "2) Balance".
        Regex("""(?m)^\s*\d+[.)]\s+\S"""),
        Regex(
            """\b(select|choose|reply\s+with|enter|send\s+\d|confirm\s+with|option)\b""",
            RegexOption.IGNORE_CASE
        )
    )

    private val errorPatterns = listOf(
        Regex(
            """\b(failed|failure|error|invalid|incorrect|wrong|denied|declined|rejected|unable|cannot|can't|insufficient|not\s+enough|no\s+balance|service\s+unavailable|try\s+again)\b""",
            RegexOption.IGNORE_CASE
        )
    )

    fun classify(response: String): UssdResponseKind {
        val text = response.trim()
        if (text.isEmpty()) return UssdResponseKind.COMPLETED
        if (promptPatterns.any { it.containsMatchIn(text) }) {
            return UssdResponseKind.INTERACTIVE_PROMPT
        }
        if (errorPatterns.any { it.containsMatchIn(text) }) {
            return UssdResponseKind.ERROR
        }
        return UssdResponseKind.COMPLETED
    }
}
