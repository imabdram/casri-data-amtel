package com.amtel.autorecharge.domain.usecase

import com.amtel.autorecharge.domain.repository.TransactionRepository
import java.util.Calendar

internal fun startOfTodayMillis(): Long = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

/** Rebuilds today's completed/failed counts and updates the single summary notification. */
internal suspend fun TransactionRepository.refreshDailySummary(notifier: SmsNotifier) {
    val summary = getDailyTransactionSummary(startOfTodayMillis())
    notifier.showDailySummary(summary.completed, summary.failed)
}
