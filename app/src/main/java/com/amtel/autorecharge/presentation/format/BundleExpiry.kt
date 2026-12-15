package com.amtel.autorecharge.presentation.format

import com.amtel.autorecharge.domain.model.PlanType
import java.util.concurrent.TimeUnit

fun bundleExpiryDurationMs(plan: PlanType, bundleLabel: String?): Long? {
    if (plan == PlanType.TANAAD_ZONE_1 || plan == PlanType.TANAAD_ZONE_2) return null
    val label = bundleLabel ?: return null
    val duration = Regex("""(\d+)\s*(hours?|hrs?|h|days?|d)""", RegexOption.IGNORE_CASE)
        .find(label)
    if (duration != null) {
        val amount = duration.groupValues[1].toLongOrNull() ?: return null
        val unit = duration.groupValues[2].lowercase()
        return if (unit.startsWith("d")) {
            TimeUnit.DAYS.toMillis(amount)
        } else {
            TimeUnit.HOURS.toMillis(amount)
        }
    }
    return when {
        label.contains("weekly", ignoreCase = true) -> TimeUnit.DAYS.toMillis(7)
        label.contains("monthly", ignoreCase = true) -> TimeUnit.DAYS.toMillis(30)
        else -> null
    }
}

fun formatRemainingBundleTime(expiryTimestamp: Long, now: Long): String {
    val remainingMs = expiryTimestamp - now
    if (remainingMs <= 0L) return "Expired"

    val hoursRemaining = (remainingMs / TimeUnit.HOURS.toMillis(1)).coerceAtLeast(1)
    val days = hoursRemaining / 24
    val hours = hoursRemaining % 24
    return buildList {
        if (days > 0) add("$days ${if (days == 1L) "day" else "days"}")
        if (hours > 0) add("$hours ${if (hours == 1L) "hour" else "hours"}")
    }.joinToString(" ")
}
