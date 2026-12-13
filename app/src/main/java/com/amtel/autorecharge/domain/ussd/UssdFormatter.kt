package com.amtel.autorecharge.domain.ussd

import com.amtel.autorecharge.domain.model.PlanType

object UssdFormatter {

    fun formatAmount(amount: Double): String {
        return when {
            amount % 1.0 == 0.0 -> amount.toInt().toString()
            amount < 1.0 -> amount.toString()
                .trimEnd('0')
                .trimEnd('.')
                .replace(".", "")
            else -> amount.toString()
                .trimEnd('0')
                .trimEnd('.')
                .replace(".", "*")
        }
    }

    fun buildUssd(
        plan: PlanType,
        rechargeNumber: String,
        amount: Double,
        pin: String
    ): String {
        val prefix = plan.prefix
        val formattedAmount = formatAmount(amount)
        val base = "*$prefix*$rechargeNumber*$formattedAmount"
        return if (pin.isNotBlank()) "$base*$pin#" else "$base#"
    }
}
