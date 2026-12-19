package com.amtel.autorecharge.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.amtel.autorecharge.R
import com.amtel.autorecharge.domain.usecase.SmsNotifier
import com.amtel.autorecharge.presentation.MainActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) : SmsNotifier {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    // Each notification gets its own id so a newer one never replaces an earlier one.
    private val nextNotificationId = AtomicInteger(1_000)

    init {
        createChannels()
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            listOf(
                NotificationChannel(
                    CHANNEL_SERVICE,
                    context.getString(R.string.channel_auto_recharge),
                    NotificationManager.IMPORTANCE_LOW
                ),
                NotificationChannel(
                    CHANNEL_PAYMENT,
                    "Payments",
                    NotificationManager.IMPORTANCE_HIGH
                ),
                NotificationChannel(
                    CHANNEL_ALERT,
                    "Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                )
            ).forEach(notificationManager::createNotificationChannel)
        }
    }

    fun foregroundNotification(): android.app.Notification {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_SERVICE)
            .setContentTitle(context.getString(R.string.service_active))
            .setContentText(context.getString(R.string.service_tap_to_open))
            // Dedicated monochrome status icon; the launcher artwork is colored and not a
            // valid notification small icon on every OEM.
            .setSmallIcon(R.drawable.ic_notification_service)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun canNotify(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                androidx.core.content.ContextCompat.checkSelfPermission(
                    context, android.Manifest.permission.POST_NOTIFICATIONS
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    override fun showPaymentNotification(title: String, message: String, action: String?) {
        if (!canNotify()) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("destination", action)
        }
        val id = nextNotificationId.getAndIncrement()
        val pendingIntent = PendingIntent.getActivity(
            context, id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_PAYMENT)
            .setContentTitle(title)
            .setContentText(message)
            .setSmallIcon(
                if (action == "unknown") R.drawable.ic_notification_unknown
                else R.drawable.ic_notification_success
            )
            .setColor(
                context.getColor(
                    if (action == "unknown") R.color.casri_warning else R.color.casri_success
                )
            )
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        notificationManager.notify(id, notification)
    }

    override fun showAlert(title: String, message: String) {
        if (!canNotify()) return
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERT)
            .setContentTitle(title)
            .setContentText(message)
            .setSmallIcon(R.drawable.ic_notification_error)
            .setColor(context.getColor(R.color.casri_danger))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        notificationManager.notify(nextNotificationId.getAndIncrement(), notification)
    }

    companion object {
        const val CHANNEL_SERVICE = "cdar_service"
        const val CHANNEL_PAYMENT = "cdar_payment"
        const val CHANNEL_ALERT = "cdar_alert"
    }
}
