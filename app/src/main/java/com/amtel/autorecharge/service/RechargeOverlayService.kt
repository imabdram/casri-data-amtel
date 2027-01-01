package com.amtel.autorecharge.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ProgressBar
import android.widget.TextView
import com.amtel.autorecharge.R
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.min

@AndroidEntryPoint
class RechargeOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var countdownJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val customerName = intent?.getStringExtra(EXTRA_TITLE) ?: "Recharge"
        val rechargeNumber = intent?.getStringExtra(EXTRA_NUMBER) ?: ""
        val amount = intent?.getDoubleExtra(EXTRA_AMOUNT, 0.0) ?: 0.0
        val ussdCode = intent?.getStringExtra(EXTRA_USSD_CODE).orEmpty()
        val durationMs = intent?.getIntExtra(EXTRA_DURATION_MS, 10_000) ?: 10_000

        showOverlay(customerName, rechargeNumber, amount, ussdCode, durationMs)
        return START_NOT_STICKY
    }

    private fun showOverlay(
        customerName: String,
        rechargeNumber: String,
        amount: Double,
        ussdCode: String,
        durationMs: Int
    ) {
        removeOverlay()

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val density = resources.displayMetrics.density
        val screenWidth = resources.displayMetrics.widthPixels
        val overlayWidth = min((screenWidth * 0.88f).toInt(), (400 * density).toInt())

        val params = WindowManager.LayoutParams(
            overlayWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        overlayView = LayoutInflater.from(this).inflate(R.layout.overlay_recharge, null).apply {
            findViewById<TextView>(R.id.overlayTitle).text = customerName
            findViewById<TextView>(R.id.overlayNumber).text = rechargeNumber
            findViewById<TextView>(R.id.overlayAmount).text = formatAmount(amount)
            findViewById<TextView>(R.id.overlayUssd).apply {
                text = ussdCode
                visibility = if (ussdCode.isBlank()) View.GONE else View.VISIBLE
            }
            findViewById<View>(R.id.overlayCancel).setOnClickListener {
                // Target the app explicitly so the dynamically registered, non-exported
                // receiver in AndroidRechargeOverlayController always receives the event.
                sendBroadcast(Intent(ACTION_CANCEL_RECHARGE).setPackage(packageName))
                removeOverlay()
            }
            setOnTouchListener(object : View.OnTouchListener {
                private var initialX = 0
                private var initialY = 0
                private var touchX = 0f
                private var touchY = 0f

                override fun onTouch(v: View, event: MotionEvent): Boolean {
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            initialX = params.x
                            initialY = params.y
                            touchX = event.rawX
                            touchY = event.rawY
                            return true
                        }

                        MotionEvent.ACTION_MOVE -> {
                            params.x = initialX + (event.rawX - touchX).toInt()
                            params.y = initialY + (event.rawY - touchY).toInt()
                            windowManager?.updateViewLayout(this@apply, params)
                            return true
                        }
                    }
                    return false
                }
            })
        }

        windowManager?.addView(overlayView, params)

        // A short vibration tells the operator that the recharge countdown started.
        runCatching {
            val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                vibrator?.vibrate(android.os.VibrationEffect.createOneShot(100, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(100)
            }
        }

        val countdownView = overlayView?.findViewById<TextView>(R.id.overlayCountdown)
        val progressView = overlayView?.findViewById<ProgressBar>(R.id.overlayProgress)
        countdownJob = CoroutineScope(Dispatchers.Main).launch {
            val totalMs = durationMs.coerceAtLeast(1).toLong()
            var elapsedMs = 0L
            countdownView?.text = formatSeconds(totalMs)
            progressView?.progress = 100
            while (elapsedMs < totalMs) {
                delay(100)
                elapsedMs = (elapsedMs + 100).coerceAtMost(totalMs.toLong())
                countdownView?.text = formatSeconds(totalMs - elapsedMs)
                progressView?.progress =
                    ((1f - elapsedMs.toFloat() / totalMs) * 100).toInt().coerceIn(0, 100)
            }
            countdownView?.text = "Sent"
            progressView?.progress = 100
            delay(1000)
            removeOverlay()
        }
    }

    private fun removeOverlay() {
        countdownJob?.cancel()
        countdownJob = null
        overlayView?.let {
            windowManager?.removeView(it)
            overlayView = null
        }
    }

    private fun formatSeconds(remainingMs: Long): String =
        String.format(Locale.US, "Sending in %ds", ((remainingMs + 999) / 1000).toInt())

    private fun formatAmount(amount: Double): String =
        if (amount % 1.0 == 0.0) {
            String.format(Locale.US, "$%.0f", amount)
        } else {
            String.format(Locale.US, "$%.2f", amount)
        }

    override fun onDestroy() {
        removeOverlay()
        super.onDestroy()
    }

    companion object {
        const val ACTION_CANCEL_RECHARGE = "com.amtel.autorecharge.ACTION_CANCEL_RECHARGE"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_NUMBER = "recharge_number"
        private const val EXTRA_AMOUNT = "amount"
        private const val EXTRA_USSD_CODE = "ussd_code"
        private const val EXTRA_DURATION_MS = "duration_ms"

        fun start(
            context: Context,
            customerName: String,
            rechargeNumber: String,
            amount: Double,
            ussdCode: String,
            durationMs: Int = 10_000
        ) {
            val intent = Intent(context, RechargeOverlayService::class.java).apply {
                putExtra(EXTRA_TITLE, customerName)
                putExtra(EXTRA_NUMBER, rechargeNumber)
                putExtra(EXTRA_AMOUNT, amount)
                putExtra(EXTRA_USSD_CODE, ussdCode)
                putExtra(EXTRA_DURATION_MS, durationMs)
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, RechargeOverlayService::class.java))
        }
    }
}
