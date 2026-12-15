package com.amtel.autorecharge.service

import android.app.Service
import android.app.ForegroundServiceStartNotAllowedException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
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

        fun start(context: Context): Boolean {
            val intent = Intent(context, AutoRechargeForegroundService::class.java)
            return try {
                ContextCompat.startForegroundService(context, intent)
                true
            } catch (error: ForegroundServiceStartNotAllowedException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Log.w(TAG, "Android rejected the foreground service start.", error)
                }
                false
            } catch (error: SecurityException) {
                Log.w(TAG, "Foreground service start is missing a required permission.", error)
                false
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, AutoRechargeForegroundService::class.java)
            context.stopService(intent)
        }

        private const val TAG = "AutoRechargeService"
    }
}
