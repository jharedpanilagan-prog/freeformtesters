package dev.freeform.launcher

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

class FloatingBubbleService : Service() {
    private var wm: WindowManager? = null
    private var bubble: TextView? = null

    override fun onCreate() {
        super.onCreate()
        val id = "floating_launcher"
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(id, "Floating launcher", NotificationManager.IMPORTANCE_LOW))
        val notification = if (Build.VERSION.SDK_INT >= 26)
            Notification.Builder(this, id).setContentTitle("FreeForm circle is active")
                .setContentText("Drag the circle anywhere; tap to open favorites").setSmallIcon(android.R.drawable.ic_menu_view).build()
        else Notification.Builder(this).setContentTitle("FreeForm circle is active")
            .setContentText("Drag the circle anywhere; tap to open favorites")
            .setSmallIcon(android.R.drawable.ic_menu_view).build()
        startForeground(7, notification)
        showBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun showBubble() {
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val view = TextView(this).apply {
            text = "✦"; textSize = 25f; typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER; setTextColor(0xFF17130A.toInt())
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFFFFC94A.toInt()); setStroke(dp(2), 0xFFFFE29A.toInt())
            }
            elevation = dp(12).toFloat()
            contentDescription = "FreeForm favorites. Drag to move, tap to open."
        }
        val size = dp(56)
        val lp = WindowManager.LayoutParams(size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (resources.displayMetrics.widthPixels - size - dp(14)).coerceAtLeast(0)
            y = dp(220).coerceAtMost((resources.displayMetrics.heightPixels - size).coerceAtLeast(0))
        }
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var dragged = false
        view.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX
                    downY = e.rawY
                    startX = lp.x
                    startY = lp.y
                    dragged = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - downX).toInt()
                    val dy = (e.rawY - downY).toInt()
                    if (abs(dx) > dp(5) || abs(dy) > dp(5)) dragged = true
                    val maxX = (resources.displayMetrics.widthPixels - size).coerceAtLeast(0)
                    val maxY = (resources.displayMetrics.heightPixels - size).coerceAtLeast(0)
                    lp.x = (startX + dx).coerceIn(0, maxX)
                    lp.y = (startY + dy).coerceIn(0, maxY)
                    try { wm?.updateViewLayout(view, lp) } catch (_: Throwable) {}
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragged) {
                        try {
                            val i = Intent(this, FloatingFavoritesService::class.java)
                                .setAction(FloatingFavoritesService.ACTION_TOGGLE)
                            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
                        } catch (t: Throwable) {
                            Toast.makeText(this, "Unable to open favorites: ${t.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                    true
                }
                else -> true
            }
        }
        try { wm?.addView(view, lp); bubble = view } catch (_: Throwable) { stopSelf() }
    }

    override fun onDestroy() {
        bubble?.let { try { wm?.removeView(it) } catch (_: Throwable) {} }
        bubble = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}