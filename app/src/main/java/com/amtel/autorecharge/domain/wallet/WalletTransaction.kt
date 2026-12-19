package com.amtel.autorecharge.domain.wallet

/**
 * One financial event extracted from a provider SMS or an imported statement row.
 *
 * [amount] is always positive; [type] determines the direction, so the same message can be
 * stored without losing whether money entered or left the wallet. Use [signedAmount] when
 * updating a running balance.
 */
data class WalletTransaction(
    val id: String,
    val provider: String,
    val type: WalletTransactionType,
    val amount: Double,
    val currency: String = DEFAULT_CURRENCY,
    val counterparty: String? = null,
    val phone: String? = null,
    val merchantCode: String? = null,
    val smsTimestamp: Long? = null,
    val reportedBalance: Double? = null,
    val rawSms: String = "",
    val parsedAt: Long = System.currentTimeMillis()
) {
    /** True when the provider itself stated the resulting balance in this message. */
    val isVerified: Boolean get() = reportedBalance != null

    /** Amount applied to the running balance. Unknown events are never counted. */
    val signedAmount: Double
        get() = when (type) {
            WalletTransactionType.IN,
            WalletTransactionType.DEPOSIT,
            WalletTransactionType.SALARY -> amount

            WalletTransactionType.OUT,
            WalletTransactionType.WITHDRAWAL,
            WalletTransactionType.TOPUP -> -amount

            WalletTransactionType.UNKNOWN -> 0.0
        }

    /** Stable ordering key: undated messages sort last instead of jumping to the top. */
    val effectiveTimestamp: Long get() = smsTimestamp ?: parsedAt

    companion object {
        const val DEFAULT_CURRENCY = "USD"
    }
}

enum class WalletTransactionType {
    IN,
    OUT,
    DEPOSIT,
    WITHDRAWAL,
    SALARY,
    TOPUP,
    UNKNOWN;

    companion object {
        /** Reads a CSV type/direction value, accepting common aliases and English labels. */
        fun fromCsv(value: String?): WalletTransactionType? {
            val text = value?.trim()?.lowercase().orEmpty()
            if (text.isEmpty()) return null
            return when (text) {
                "in", "received", "receive", "credit", "incoming" -> IN
                "out", "sent", "send", "debit", "outgoing", "transfer" -> OUT
                "deposit", "deposited" -> DEPOSIT
                "withdrawal", "withdraw", "withdrawn" -> WITHDRAWAL
                "salary" -> SALARY
                "topup", "top-up", "top_up", "airtime" -> TOPUP
                "unknown" -> UNKNOWN
                else -> entries.firstOrNull { it.name.equals(text, ignoreCase = true) }
            }
        }
    }
}
