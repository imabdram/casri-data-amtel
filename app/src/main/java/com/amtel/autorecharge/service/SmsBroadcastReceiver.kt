package com.amtel.autorecharge.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.data.online.OnlineSessionStore
import com.amtel.autorecharge.domain.model.ParsedSms
import com.amtel.autorecharge.domain.parser.SmsParserRegistry
import com.amtel.autorecharge.domain.parser.SmsProviderHeader
import com.amtel.autorecharge.domain.repository.WalletBalanceRepository
import com.amtel.autorecharge.domain.ussd.SimSelectionPolicy
import com.amtel.autorecharge.domain.usecase.ProcessIncomingSmsUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SmsBroadcastReceiver : BroadcastReceiver() {

    @Inject
    lateinit var parserRegistry: SmsParserRegistry

    @Inject
    lateinit var processIncomingSms: ProcessIncomingSmsUseCase

    @Inject
    lateinit var settings: SettingsDataStore

    @Inject
    lateinit var sessionStore: OnlineSessionStore

    @Inject
    lateinit var walletBalanceRepository: WalletBalanceRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        // Signed out or wiped: process nothing, store nothing, queue nothing.
        if (sessionStore.get() == null) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val sender = messages.firstOrNull()?.originatingAddress ?: return
        val fullBody = messages.joinToString("") { it.messageBody ?: "" }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val trustedProvider = when {
                    settings.sahalSenders.first().any { it.equals(sender, ignoreCase = true) } -> "SAHAL"
                    settings.mycashSenders.first().any { it.equals(sender, ignoreCase = true) } -> "MYCASH"
                    settings.evcSenders.first().any { it.equals(sender, ignoreCase = true) } -> "EVC"
                    settings.amtelConfirmSenders.first().any { it.equals(sender, ignoreCase = true) } -> "AMTEL_CONFIRM"
                    else -> null
                }
                // An untrusted sender may still update a wallet balance when the message header
                // names the provider, but it never creates a payment, unknown payment or recharge.
                val provider = trustedProvider ?: SmsProviderHeader.providerOf(fullBody) ?: return@launch

                if (provider != "AMTEL_CONFIRM") {
                    // "Not on this phone" describes where the payment SIM lives; it must not
                    // switch off SMS monitoring. "Both SIMs" accepts either detected SIM.
                    val paymentSource = settings.paymentSmsSubscriptionId.first()
                    val receivedOnSim = intent.getIntExtra("subscription", -1)
                    if (!SimSelectionPolicy.acceptsPaymentSms(paymentSource, receivedOnSim)) {
                        return@launch
                    }
                }

                val parsed = parserRegistry.parseByProvider(provider, sender, fullBody)
                    ?: parserRegistry.parse(sender, fullBody)
                    ?: return@launch
                if (trustedProvider != null) {
                    processIncomingSms(parsed)
                } else {
                    when (parsed) {
                        is ParsedSms.Payment -> walletBalanceRepository.recordFromPayment(parsed)
                        is ParsedSms.MyCashTopUp -> walletBalanceRepository.recordMyCashTopUp(parsed)
                        else -> Unit
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
