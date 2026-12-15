package com.amtel.autorecharge.domain.ussd

object AmtelPinRules {
    fun validationError(pin: String): String? = when {
        pin.isEmpty() -> null
        pin.any { !it.isDigit() } -> "Amtel PIN must contain digits only."
        pin.length < 4 -> "Amtel PIN must be at least 4 digits."
        else -> null
    }
}
