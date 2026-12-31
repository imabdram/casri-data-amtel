package com.amtel.autorecharge.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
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
                ),
                NotificationChannel(
                    CHANNEL_SUMMARY,
                    "Daily summary",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Updates one notification with today's completed and failed counts"
                    setShowBadge(false)
                }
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

    /**
     * Puts a short marker at the very start of the notification text, in the matching semantic
     * color. It mirrors the notification's small icon without relying on an emoji.
     */
    private fun marked(message: String, symbol: String, colorRes: Int): CharSequence {
        val text = SpannableString("$symbol $message")
        text.setSpan(
            ForegroundColorSpan(ContextCompat.getColor(context, colorRes)),
            0,
            symbol.length,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        return text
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
        val unknown = action == "unknown"
        val markerColor = if (unknown) R.color.casri_warning else R.color.casri_success
        val body = marked(message, if (unknown) "?" else "✓", markerColor)
        val notification = NotificationCompat.Builder(context, CHANNEL_PAYMENT)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setSmallIcon(
                if (unknown) R.drawable.ic_notification_unknown
                else R.drawable.ic_notification_success
            )
            .setColor(context.getColor(markerColor))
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
            .setContentText(marked(message, "!", R.color.casri_danger))
            .setSmallIcon(R.drawable.ic_notification_error)
            .setColor(context.getColor(R.color.casri_danger))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        notificationManager.notify(nextNotificationId.getAndIncrement(), notification)
    }

    override fun showDailySummary(completed: Int, failed: Int) {
        if (!canNotify()) return
        val successText = "✓ Done $completed"
        val failedText = "✗ Failed $failed"
        val gap = "   "
        val body = SpannableString("$successText$gap$failedText")
        body.setSpan(
            ForegroundColorSpan(ContextCompat.getColor(context, R.color.casri_success)),
            0,
            successText.length,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        body.setSpan(
            ForegroundColorSpan(ContextCompat.getColor(context, R.color.casri_danger)),
            successText.length + gap.length,
            body.length,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            DAILY_SUMMARY_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_SUMMARY)
            .setContentTitle("Today's transactions")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setSmallIcon(R.drawable.ic_notification_success)
            .setColor(context.getColor(R.color.casri_success))
            .setContentIntent(pendingIntent)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        // Same ID every time: Android updates the existing notification in place.
        notificationManager.notify(DAILY_SUMMARY_ID, notification)
    }

    companion object {
        const val CHANNEL_SERVICE = "cdar_service"
        const val CHANNEL_PAYMENT = "cdar_payment"
        const val CHANNEL_ALERT = "cdar_alert"
        const val CHANNEL_SUMMARY = "cdar_summary"
        const val DAILY_SUMMARY_ID = 900
    }
}
