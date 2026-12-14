package com.amtel.autorecharge.presentation.format

import com.amtel.autorecharge.domain.model.PlanType
import java.text.SimpleDateFormat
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

fun formatDateTime(timestamp: Long): String =
    SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(timestamp))

fun formatDay(timestamp: Long): String =
    SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(timestamp))

fun formatShortDay(timestamp: Long): String =
    SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(timestamp))

fun formatTime(timestamp: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))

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
