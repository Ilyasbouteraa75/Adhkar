package com.example.adhkar

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView

class OverlayService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val hide = Runnable { removeOverlay() }
    private var overlayView: View? = null
    private lateinit var wm: WindowManager
    private lateinit var store: Store

    private val tick = object : Runnable {
        override fun run() {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            if (pm.isInteractive) remind()
            if (store.enabled) handler.postDelayed(this, store.interval * 60_000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        store = Store(this)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground()
        handler.removeCallbacks(tick)
        if (store.finished) {
            finishCounting()
            return START_NOT_STICKY
        }
        // عند الضغط على زر التشغيل يظهر ذكر فورا، ليتأكد المستخدم أنه يعمل
        val first = if (intent?.getBooleanExtra(EXTRA_NOW, false) == true) 800L else store.interval * 60_000L
        handler.postDelayed(tick, first)
        return START_STICKY
    }

    private fun startAsForeground() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "تشغيل الأذكار", NotificationManager.IMPORTANCE_MIN)
        )
        val notification = notification(CHANNEL, "أذكار تعمل", "كل ${store.interval} دقيقة")
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, notification)
        }
    }

    private fun notification(channel: String, title: String, text: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, channel)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentIntent(open)
            .build()
    }

    private fun remind() {
        val dhikr = store.next()
        val n = store.count + 1
        val shown = show(if (store.showCount) "$dhikr  ($n)" else dhikr)
        if (!shown) return          // لا نحسب ذكرا لم يظهر
        store.count = n
        if (store.finished) handler.postDelayed({ finishCounting() }, store.duration * 1000L + 300L)
    }

    /** وصل العدد الأقصى: نخبر المستخدم بدل أن نتوقف في صمت */
    private fun finishCounting() {
        store.enabled = false
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_DONE, "اكتمال العدد", NotificationManager.IMPORTANCE_DEFAULT)
        )
        nm.notify(2, notification(CHANNEL_DONE, "اكتمل العدد: ${store.count}", "افتح التطبيق وصفّر العدّاد لتبدأ من جديد"))
        stopSelf()
    }

    private fun show(message: String): Boolean {
        removeOverlay()
        val d = resources.displayMetrics.density
        val tv = TextView(this).apply {
            text = message
            setTextColor(Color.parseColor("#14321F"))
            textSize = store.textSize.toFloat()
            gravity = Gravity.CENTER
            textDirection = View.TEXT_DIRECTION_RTL
            maxWidth = (resources.displayMetrics.widthPixels * 0.9f).toInt()
            setPadding((20 * d).toInt(), (12 * d).toInt(), (20 * d).toInt(), (12 * d).toInt())
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F1FAF3"))
                setStroke((2 * d).toInt(), Color.parseColor("#2E7D4F"))
                cornerRadius = 26 * d
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            val vertical = when (store.position) {
                1 -> Gravity.CENTER_VERTICAL
                2 -> Gravity.BOTTOM
                else -> Gravity.TOP
            }
            gravity = vertical or Gravity.CENTER_HORIZONTAL
            y = if (store.position == 1) 0 else (56 * d).toInt()
            // أندرويد 12 وما بعده يمنع اللمس خلف النوافذ غير الشفافة، وهذا أقصى حد مسموح
            alpha = if (Build.VERSION.SDK_INT >= 31) 0.8f else 0.95f
        }
        return try {
            wm.addView(tv, params)
            overlayView = tv
            handler.postDelayed(hide, store.duration * 1000L)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private fun removeOverlay() {
        handler.removeCallbacks(hide)
        overlayView?.let {
            try { wm.removeView(it) } catch (_: Exception) {}
        }
        overlayView = null
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        removeOverlay()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val EXTRA_NOW = "now"
        private const val CHANNEL = "adhkar_channel"
        private const val CHANNEL_DONE = "adhkar_done"
    }
}
