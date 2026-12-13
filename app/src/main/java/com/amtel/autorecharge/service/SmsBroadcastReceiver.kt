package com.amtel.autorecharge.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.amtel.autorecharge.domain.parser.SmsParserRegistry
import com.amtel.autorecharge.domain.usecase.ProcessIncomingSmsUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SmsBroadcastReceiver : BroadcastReceiver() {

    @Inject
    lateinit var parserRegistry: SmsParserRegistry

    @Inject
    lateinit var processIncomingSms: ProcessIncomingSmsUseCase

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val sender = messages.firstOrNull()?.originatingAddress ?: return
        val fullBody = messages.joinToString("") { it.messageBody ?: "" }

        val parsed = parserRegistry.parse(sender, fullBody) ?: return

        CoroutineScope(Dispatchers.IO).launch {
            processIncomingSms(parsed)
        }
    }
}
