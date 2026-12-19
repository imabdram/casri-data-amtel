package com.amtel.autorecharge.domain.wallet

import kotlin.math.abs

/**
 * Maintains the authoritative wallet balance.
 *
 * Rule: a balance reported by the provider always wins for [BalanceState.current]. The running
 * [BalanceState.calculatedBalance] is only an audit trail: it starts from the first reported
 * balance (there is no earlier history to anchor to), adds or subtracts each transaction, and is
 * compared with the latest report. A mismatch is flagged but never overwrites the reported value.
 *
 * Older messages may arrive after newer ones. A reported balance whose timestamp is older than
 * the last accepted report is therefore ignored for [BalanceState.current], while its amount is
 * still folded into the audit total so the discrepancy stays visible.
 */
class BalanceEngine(
    private val tolerance: Double = DEFAULT_TOLERANCE
) {
    data class Applied(
        val state: BalanceState,
        val flaggedForReview: Boolean,
        val ignoredAsDuplicate: Boolean = false
    )

    fun apply(transaction: WalletTransaction, previous: BalanceState): Applied {
        if (transaction.id == previous.lastTransactionId) {
            return Applied(previous, previous.needsReview, ignoredAsDuplicate = true)
        }

        val reported = transaction.reportedBalance?.takeIf { it.isFinite() && it >= 0.0 }
        val reportedAt = transaction.smsTimestamp ?: transaction.parsedAt
        val isNewerReport = reported != null &&
            (previous.lastReportedAt == null || reportedAt >= previous.lastReportedAt)

        // The first report is the anchor for the running total. Before it exists there is no
        // baseline, so adding amounts to zero would produce a meaningless discrepancy.
        val calculated = if (previous.hasReportedBalance || !isNewerReport) {
            previous.calculatedBalance + transaction.signedAmount
        } else {
            reported!!
        }

        val lastReported = if (isNewerReport) reported else previous.lastReportedBalance
        val lastReportedAt = if (isNewerReport) reportedAt else previous.lastReportedAt
        val current = if (isNewerReport) reported else previous.current
        val discrepancy = lastReported?.let { calculated - it } ?: 0.0

        val state = BalanceState(
            current = current,
            lastReportedBalance = lastReported,
            lastReportedAt = lastReportedAt,
            calculatedBalance = calculated,
            discrepancy = discrepancy,
            lastTransactionId = transaction.id
        )
        return Applied(state, flaggedForReview = abs(discrepancy) > tolerance)
    }

    /** Replays an already ordered history. The importer sorts before calling this. */
    fun applyAll(
        transactions: List<WalletTransaction>,
        initial: BalanceState = BalanceState()
    ): BalanceState = transactions.fold(initial) { state, transaction ->
        apply(transaction, state).state
    }

    companion object {
        const val DEFAULT_TOLERANCE = 0.01
    }
}
