package com.amtel.autorecharge.presentation.account

/** Pure, JVM-testable validation for the Account forms. */
object AccountFormValidation {

    const val MIN_PASSWORD_LENGTH = 10

    private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

    data class SignInErrors(
        val identifier: String? = null,
        val password: String? = null
    ) {
        val hasErrors: Boolean get() = identifier != null || password != null
    }

    data class PasswordChangeErrors(
        val current: String? = null,
        val new: String? = null,
        val confirm: String? = null
    ) {
        val hasErrors: Boolean get() = current != null || new != null || confirm != null
    }

    fun isValidIdentifier(value: String): Boolean {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return false
        return if (trimmed.contains('@')) {
            EMAIL.matches(trimmed)
        } else {
            trimmed.length >= 3 && trimmed.none { it.isWhitespace() }
        }
    }

    fun signIn(identifier: String, password: String): SignInErrors = SignInErrors(
        identifier = when {
            identifier.isBlank() -> "Enter your username or email"
            !isValidIdentifier(identifier) -> "Enter a valid email or username"
            else -> null
        },
        password = if (password.isBlank()) "Enter your password" else null
    )

    fun passwordChange(current: String, new: String, confirm: String): PasswordChangeErrors =
        PasswordChangeErrors(
            current = if (current.isBlank()) "Enter your current password" else null,
            new = when {
                new.isBlank() -> "Enter a new password"
                new.length < MIN_PASSWORD_LENGTH -> "Use at least $MIN_PASSWORD_LENGTH characters"
                else -> null
            },
            confirm = when {
                confirm.isBlank() -> "Confirm your new password"
                confirm != new -> "Passwords do not match"
                else -> null
            }
        )
}
