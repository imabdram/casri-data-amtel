package com.amtel.autorecharge.domain.ussd

/** Local number formats accepted when adding or editing a customer. */
object CustomerNumberRules {

    /** Payer numbers must use 090 / 061 / 063 / 071, with or without the leading 0. */
    fun paymentNumberError(input: String): String? = validate(
        input = input,
        tenDigitPrefixes = setOf("090", "061", "063", "071"),
        nineDigitPrefixes = setOf("90", "61", "63", "71"),
        label = "Payment number",
        example = "090xxxxxxx / 90xxxxxxx, 061xxxxxxx / 61xxxxxxx, 063xxxxxxx / 63xxxxxxx, or 071xxxxxxx / 71xxxxxxx"
    )

    /** Amtel recharge numbers must be 071xxxxxxx or the same 9 digits without the 0. */
    fun rechargeNumberError(input: String): String? = validate(
        input = input,
        tenDigitPrefixes = setOf("071"),
        nineDigitPrefixes = setOf("71"),
        label = "Amtel recharge number",
        example = "071xxxxxxx or 71xxxxxxx"
    )

    private fun validate(
        input: String,
        tenDigitPrefixes: Set<String>,
        nineDigitPrefixes: Set<String>,
        label: String,
        example: String
    ): String? {
        if (input.isBlank()) return null
        if (input.any { it !in '0'..'9' && it !in ALLOWED_FORMATTING }) {
            return "$label must contain digits only."
        }

        val digits = input.filter { it in '0'..'9' }
        val valid = when (digits.length) {
            9 -> nineDigitPrefixes.any { prefix -> digits.startsWith(prefix) }
            10 -> tenDigitPrefixes.any { prefix -> digits.startsWith(prefix) }
            else -> false
        }
        return if (valid) null else "$label must be $example."
    }

    private val ALLOWED_FORMATTING = setOf(' ', '-', '(', ')', '+', '\u00A0')
}
