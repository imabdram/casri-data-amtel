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
import android.widget.TextView
import com.amtel.autorecharge.R
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@AndroidEntryPoint
class RechargeOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var countdownJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "Recharge"
        val ussdCode = intent?.getStringExtra(EXTRA_USSD_CODE) ?: ""
        val durationMs = intent?.getIntExtra(EXTRA_DURATION_MS, 5000) ?: 5000

        showOverlay(title, ussdCode, durationMs)
        return START_NOT_STICKY
    }

    private fun showOverlay(title: String, ussdCode: String, durationMs: Int) {
        removeOverlay()

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 100
        }

        overlayView = LayoutInflater.from(this).inflate(R.layout.overlay_recharge, null).apply {
            findViewById<TextView>(R.id.overlayTitle).text = title
            findViewById<TextView>(R.id.overlayUssd).text = ussdCode
            findViewById<View>(R.id.overlayCancel).setOnClickListener {
                sendBroadcast(Intent(ACTION_CANCEL_RECHARGE))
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

        val countdownView = overlayView?.findViewById<TextView>(R.id.overlayCountdown)
        countdownJob = CoroutineScope(Dispatchers.Main).launch {
            var remaining = durationMs / 1000
            while (remaining >= 0) {
                countdownView?.text = remaining.toString()
                delay(1000)
                remaining--
            }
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

    override fun onDestroy() {
        removeOverlay()
        super.onDestroy()
    }

    companion object {
        const val ACTION_CANCEL_RECHARGE = "com.amtel.autorecharge.ACTION_CANCEL_RECHARGE"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_USSD_CODE = "ussd_code"
        private const val EXTRA_DURATION_MS = "duration_ms"

        fun start(context: Context, title: String, ussdCode: String, durationMs: Int = 5000) {
            val intent = Intent(context, RechargeOverlayService::class.java).apply {
                putExtra(EXTRA_TITLE, title)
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
