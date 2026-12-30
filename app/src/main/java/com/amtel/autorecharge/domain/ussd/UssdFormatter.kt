package com.amtel.autorecharge.domain.ussd

import com.amtel.autorecharge.domain.model.BundleDefaults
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
        val prefix = BundleDefaults.effectivePlan(plan, amount).prefix
        val formattedAmount = formatAmount(amount)
        val base = "*$prefix*$rechargeNumber*$formattedAmount"
        return if (pin.isNotBlank()) "$base*$pin#" else "$base#"
    }

    fun buildMaskedForStorage(
        plan: PlanType,
        rechargeNumber: String,
        amount: Double,
        hasPin: Boolean
    ): String = buildUssd(plan, rechargeNumber, amount, if (hasPin) "PIN" else "")

    fun maskForDisplay(
        plan: PlanType,
        rechargeNumber: String,
        amount: Double,
        storedUssdCode: String
    ): String {
        val noPinCode = buildUssd(plan, rechargeNumber, amount, "")
        val pinPrefix = noPinCode.removeSuffix("#") + "*"
        return when {
            storedUssdCode == noPinCode -> noPinCode
            storedUssdCode.startsWith(pinPrefix) && storedUssdCode.endsWith("#") ->
                "${pinPrefix}PIN#"
            else -> "USSD code hidden"
        }
    }
}
