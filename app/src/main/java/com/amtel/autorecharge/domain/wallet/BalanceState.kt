package com.amtel.autorecharge.domain.wallet

import kotlin.math.abs

/**
 * Result of replaying transactions through the [BalanceEngine].
 *
 * [current] is the only value the dashboard should show: it is the latest balance the provider
 * itself reported. [calculatedBalance] is kept for audit and [discrepancy] explains a mismatch.
 */
data class BalanceState(
    val current: Double? = null,
    val lastReportedBalance: Double? = null,
    val lastReportedAt: Long? = null,
    val calculatedBalance: Double = 0.0,
    val discrepancy: Double = 0.0,
    val lastTransactionId: String? = null
) {
    val hasReportedBalance: Boolean get() = lastReportedBalance != null

    /** True when the running total disagrees with the provider's last statement. */
    val needsReview: Boolean
        get() = hasReportedBalance && abs(discrepancy) > BalanceEngine.DEFAULT_TOLERANCE
}
