package com.amtel.autorecharge.domain.repository

import com.amtel.autorecharge.domain.model.ParsedSms
import com.amtel.autorecharge.domain.model.WalletBalance
import kotlinx.coroutines.flow.Flow

interface WalletBalanceRepository {
    fun observeAll(): Flow<List<WalletBalance>>

    /**
     * Records a balance from an already trusted, successfully parsed payment SMS.
     * Returns true only when a newer, unambiguous balance was stored.
     */
    suspend fun recordFromPayment(payment: ParsedSms.Payment): Boolean

    suspend fun recordMyCashTopUp(topUp: ParsedSms.MyCashTopUp): Boolean
}
