package com.amtel.autorecharge.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.amtel.autorecharge.notification.NotificationHelper
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class AutoRechargeForegroundService : Service() {

    @Inject
    lateinit var notificationHelper: NotificationHelper

    // Injected so the singleton is created (and its queue recovered) when the
    // service starts, even if no SMS has arrived yet.
    @Inject
    lateinit var ussdQueueManager: UssdQueueManager

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ServiceCompat.startForeground(
            this,
            FOREGROUND_NOTIFICATION_ID,
            notificationHelper.foregroundNotification(),
            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        )
        return START_STICKY
    }

    companion object {
        private const val FOREGROUND_NOTIFICATION_ID = 1

        fun start(context: Context) {
            val intent = Intent(context, AutoRechargeForegroundService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, AutoRechargeForegroundService::class.java)
            context.stopService(intent)
        }
    }
}
