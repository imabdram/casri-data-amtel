package com.amtel.autorecharge.presentation.format

import com.amtel.autorecharge.domain.model.PlanType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun formatMoney(amount: Double): String {
    val body = if (amount % 1.0 == 0.0) {
        String.format(Locale.US, "%,d", amount.toLong())
    } else {
        String.format(Locale.US, "%,.2f", amount)
    }
    return "$" + body
}

/** Exact money for statement-style surfaces: always two decimals, never a bare whole number. */
fun formatMoneyExact(amount: Double): String =
    "$" + String.format(Locale.US, "%,.2f", amount)

fun formatDateTime(timestamp: Long): String =
    SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(timestamp))

fun formatDay(timestamp: Long): String =
    SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(timestamp))

fun formatShortDay(timestamp: Long): String =
    SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(timestamp))

fun formatTime(timestamp: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))

/** Short elapsed-time label, e.g. "just now", "10 min ago", "3 h ago", "14 Dec". */
fun formatTimeAgo(timestamp: Long, now: Long): String {
    val elapsed = (now - timestamp).coerceAtLeast(0)
    val minutes = elapsed / 60_000
    return when {
        elapsed < 60_000 -> "just now"
        minutes < 60 -> "$minutes min ago"
        minutes < 24 * 60 -> "${minutes / 60} h ago"
        else -> formatShortDay(timestamp)
    }
}

/**
 * Wallet amounts use the same money shape as the rest of the dashboard. Non-USD wallets keep
 * their currency label because their symbol would be ambiguous.
 */
fun formatWalletAmount(currency: String, amount: Double): String =
    if (currency.equals("USD", ignoreCase = true)) {
        formatMoneyExact(amount)
    } else {
        "$currency " + String.format(Locale.US, "%,.2f", amount)
    }

/**
 * Human label for the wallet that delivered a payment. EVC is the Amtel card balance, not a
 * receiving method, so EVCPlus payments are labelled EVCPLUS like Sahal, Zaad and MyCash.
 */
fun paymentProviderLabel(provider: String, rawSms: String): String = when {
    provider.equals("MYCASH", ignoreCase = true) -> "MyCash"
    provider.equals("EVC", ignoreCase = true) -> "EVCPLUS"
    provider.equals("SAHAL", ignoreCase = true) && rawSms.contains("ZAAD", ignoreCase = true) -> "Zaad"
    provider.equals("SAHAL", ignoreCase = true) -> "Sahal"
    else -> provider
}

/** Device-local start of the day containing [timestamp]. */
fun startOfDay(timestamp: Long): Long = Calendar.getInstance().apply {
    timeInMillis = timestamp
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

enum class RelativeDayGroup(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    EARLIER("Earlier")
}

/** Classifies [timestamp] into a device-local day group relative to [now]. */
fun relativeDayGroup(timestamp: Long, now: Long): RelativeDayGroup {
    val today = startOfDay(now)
    return when (startOfDay(timestamp)) {
        today -> RelativeDayGroup.TODAY
        startOfDay(today - 1) -> RelativeDayGroup.YESTERDAY
        else -> RelativeDayGroup.EARLIER
    }
}

/** Short relative time, e.g. "Today · 09:59", "Yesterday · 18:04", "14 Dec · 09:59". */
fun formatRelativeTime(timestamp: Long, now: Long): String {
    val time = formatTime(timestamp)
    return when (relativeDayGroup(timestamp, now)) {
        RelativeDayGroup.TODAY -> "Today · $time"
        RelativeDayGroup.YESTERDAY -> "Yesterday · $time"
        RelativeDayGroup.EARLIER -> "${formatShortDay(timestamp)} · $time"
    }
}

fun PlanType.displayName(): String = when (this) {
    PlanType.BULAAL -> "Bulaal"
    PlanType.BULAAL_LITE -> "Bulaal Lite"
    PlanType.TANAAD_ZONE_1 -> "Tanaad Zone 1"
    PlanType.TANAAD_ZONE_2 -> "Tanaad Zone 2"
}

fun PlanType.ussdCode(): String = when (this) {
    PlanType.BULAAL -> "*918#"
    PlanType.BULAAL_LITE -> "*919#"
    PlanType.TANAAD_ZONE_1 -> "*914#"
    PlanType.TANAAD_ZONE_2 -> "*970#"
}

fun PlanType.displayWithCode(): String = "${displayName()} · ${ussdCode()}"
