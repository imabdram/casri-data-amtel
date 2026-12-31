package com.amtel.autorecharge.domain.debt

import com.amtel.autorecharge.domain.repository.DebtApplicationResult
import kotlin.math.max
import kotlin.math.min

/** Pure debt balance rules shared by the repository and unit tests. */
object DebtLedger {
    private const val EPSILON = 0.0001

    fun normalizeBalance(value: Double): Double =
        if (value.isFinite() && value > 0.0) value else 0.0

    fun validPositiveAmount(value: Double): Boolean =
        value.isFinite() && value > 0.0

    /** Applies an incoming payment to the current debt. */
    fun applyPayment(currentDebt: Double, amount: Double): DebtApplicationResult {
        val before = normalizeBalance(currentDebt)
        if (before <= EPSILON || !validPositiveAmount(amount)) {
            return DebtApplicationResult(
                appliedAmount = 0.0,
                balanceBefore = before,
                balanceAfter = before,
                cleared = before <= EPSILON,
                excessAmount = if (validPositiveAmount(amount)) amount else 0.0
            )
        }
        val applied = min(before, amount)
        val after = max(0.0, before - applied)
        val excess = max(0.0, amount - applied)
        return DebtApplicationResult(
            appliedAmount = applied,
            balanceBefore = before,
            balanceAfter = after,
            cleared = after <= EPSILON,
            excessAmount = excess
        )
    }

    /** Adds [amount] to the debt balance (an increment). Returns null for an invalid amount. */
    fun addDebt(currentDebt: Double, amount: Double): DebtApplicationResult? {
        if (!validPositiveAmount(amount)) return null
        val before = normalizeBalance(currentDebt)
        val after = before + amount
        if (!after.isFinite()) return null
        return DebtApplicationResult(
            appliedAmount = amount,
            balanceBefore = before,
            balanceAfter = after,
            cleared = false,
            excessAmount = 0.0
        )
    }

    /** Records a manual payment against the debt. Returns null when there is no debt. */
    fun recordPayment(currentDebt: Double, amount: Double): DebtApplicationResult? {
        if (!validPositiveAmount(amount)) return null
        val before = normalizeBalance(currentDebt)
        if (before <= EPSILON) return null
        return applyPayment(before, amount)
    }

    /**
     * Reverses one old event without discarding newer changes. It applies the inverse of the
     * event's own change, not the stale balance that existed before that event.
     */
    fun reverseBalance(currentDebt: Double, balanceBefore: Double, balanceAfter: Double): Double {
        val current = normalizeBalance(currentDebt)
        val before = normalizeBalance(balanceBefore)
        val after = normalizeBalance(balanceAfter)
        return normalizeBalance(current + (before - after))
    }
}
