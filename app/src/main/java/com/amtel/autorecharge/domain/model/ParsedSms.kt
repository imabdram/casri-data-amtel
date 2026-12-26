package com.amtel.autorecharge.domain.model

sealed class ParsedSms {
    data class Payment(
        val provider: String,
        val senderName: String,
        val payingNumber: String,
        val amount: Double,
        val balance: Double? = null,
        val rawSms: String,
        val uniqueKey: String,
        val timestamp: Long = System.currentTimeMillis(),
        val providerEventTimestamp: Long? = null,
        val fingerprint: String = uniqueKey,
        val myCashTopUpAmounts: List<Double> = emptyList(),
        val myCashTopUpTimestamp: Long? = null
    ) : ParsedSms()

    data class MyCashTopUp(
        val amounts: List<Double>,
        val rawSms: String,
        val timestamp: Long = System.currentTimeMillis(),
        val providerEventTimestamp: Long? = null
    ) : ParsedSms()

    data class AmtelConfirmation(
        val ref: String,
        val amount: Double,
        val rechargeNumber: String,
        val newEvcBalance: Double,
        val isReversal: Boolean = false,
        val reversedRef: String? = null,
        val updatesEvcBalance: Boolean = true,
        /** E-voucher/airtime top-up of our own balance: updates EVC balance but is not a sale. */
        val isTopUp: Boolean = false,
        val rawSms: String,
        val timestamp: Long = System.currentTimeMillis(),
        val providerEventTimestamp: Long? = null
    ) : ParsedSms()
}
