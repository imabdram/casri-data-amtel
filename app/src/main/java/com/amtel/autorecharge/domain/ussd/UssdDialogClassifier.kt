package com.amtel.autorecharge.domain.ussd

/** What a USSD response dialog tells us about the recharge. */
enum class UssdDialogOutcome {
    /** The dialog states that the recharge or transaction completed. */
    SUCCESS,

    /** The dialog states that the request failed or was rejected. */
    FAILURE,

    /** The dialog asks for another step (a menu or an input prompt). */
    PROMPT,

    /** The dialog text is not clear enough to confirm or reject the recharge. */
    UNKNOWN
}

/**
 * Classifies the text shown in the phone app's USSD response dialog.
 *
 * A dialog may confirm a transaction before the 913 SMS arrives. To avoid a false
 * confirmation, [UssdDialogOutcome.SUCCESS] needs an explicit success word. Anything
 * unclear stays [UssdDialogOutcome.UNKNOWN] and the normal SMS confirmation is used.
 */
object UssdDialogClassifier {

    private val successPatterns = listOf(
        Regex(
            """\b(success|successful|successfully|confirmed|recharged|recharge\s+(of|completed)|completed|transaction\s+complete|has\s+been\s+(processed|completed)|ku\s+shubatay|ku\s+shubtay|laguu\s+shubay|waxaa\s+lagu\s+shubay)\b""",
            RegexOption.IGNORE_CASE
        )
    )

    private val failurePatterns = listOf(
        Regex(
            """\b(unsuccessful|not\s+completed|not\s+successful|could\s+not|cannot\s+be\s+processed|failed\s+to)\b""",
            RegexOption.IGNORE_CASE
        )
    )

    fun classify(text: String): UssdDialogOutcome {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return UssdDialogOutcome.UNKNOWN
        when (UssdResponseClassifier.classify(trimmed)) {
            UssdResponseKind.INTERACTIVE_PROMPT -> return UssdDialogOutcome.PROMPT
            UssdResponseKind.ERROR -> return UssdDialogOutcome.FAILURE
            UssdResponseKind.COMPLETED -> Unit
        }
        if (successPatterns.any { it.containsMatchIn(trimmed) }) {
            return UssdDialogOutcome.SUCCESS
        }
        if (failurePatterns.any { it.containsMatchIn(trimmed) }) {
            return UssdDialogOutcome.FAILURE
        }
        return UssdDialogOutcome.UNKNOWN
    }
}
