package com.amtel.autorecharge.domain.ussd

object PhoneNormalizer {

    fun normalize(input: String?): String {
        if (input.isNullOrBlank()) return ""
        var normalized = input
            .replace("+", "")
            .replace(" ", "")
            .replace("-", "")
            .replace("(", "")
            .replace(")", "")
            .replace("\u00A0", "")

        normalized = normalized.trimStart('0')
        if (normalized.startsWith("252")) {
            normalized = normalized.drop(3)
        }
        return normalized
    }
}
