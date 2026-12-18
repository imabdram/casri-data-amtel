package com.amtel.autorecharge.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.amtel.autorecharge.data.online.RemoteRechargeCoordinator
import com.amtel.autorecharge.notification.NotificationHelper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class AutoRechargeForegroundService : Service() {

    @Inject
    lateinit var notificationHelper: NotificationHelper

    // Injected so the singleton is created (and its queue recovered) when the
    // service starts, even if no SMS has arrived yet.
    @Inject
    lateinit var ussdQueueManager: UssdQueueManager

    // Remote recharge requests are fetched while the service runs, so the other
    // phone's request can be executed without waiting for the next app launch.
    @Inject
    lateinit var remoteRechargeCoordinator: RemoteRechargeCoordinator

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var remotePollJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ServiceCompat.startForeground(
            this,
            FOREGROUND_NOTIFICATION_ID,
            notificationHelper.foregroundNotification(),
            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        )
        if (remotePollJob == null) {
            remotePollJob = scope.launch {
                while (isActive) {
                    try {
                        remoteRechargeCoordinator.pollAndExecute()
                    } catch (error: kotlinx.coroutines.CancellationException) {
                        throw error
                    } catch (_: Throwable) {
                        // A network or parsing failure must not stop later polls.
                    }
                    delay(REMOTE_POLL_INTERVAL_MS)
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val FOREGROUND_NOTIFICATION_ID = 1
        private const val REMOTE_POLL_INTERVAL_MS = 60_000L

        fun start(context: Context): Boolean {
            val intent = Intent(context, AutoRechargeForegroundService::class.java)
            return try {
                ContextCompat.startForegroundService(context, intent)
                true
            } catch (error: SecurityException) {
                Log.w(TAG, "Foreground service start is missing a required permission.", error)
                false
            } catch (error: RuntimeException) {
                Log.w(TAG, "Foreground service start rejected: ${error.javaClass.simpleName}")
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
