package com.amtel.autorecharge.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.amtel.autorecharge.data.local.SettingsDataStore
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject
    lateinit var settings: SettingsDataStore

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        CoroutineScope(Dispatchers.IO).launch {
            val masterOn = settings.masterSwitch.first()
            if (masterOn) {
                AutoRechargeForegroundService.start(context)
            }
        }
    }
}
