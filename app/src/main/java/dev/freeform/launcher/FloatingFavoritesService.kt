package dev.freeform.launcher

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.*
import android.graphics.Color

class FloatingFavoritesService : Service() {
    companion object { const val ACTION_TOGGLE = "dev.freeform.launcher.action.TOGGLE_FAVORITES" }
    private data class Entry(val label: String, val packageName: String, val activity: String)
    private var wm: WindowManager? = null
    private var panel: LinearLayout? = null
    private var params: WindowManager.LayoutParams? = null
    private var closing = false
    private var scrollContent: ScrollView? = null
    private var resizeHandle: TextView? = null
    private var minimized = false
    private var maximized = false
    private var savedWidth = 0
    private var savedHeight = 0
    private var savedX = 0
    private var savedY = 0

    override fun onCreate() {
        super.onCreate()
        val channel = "floating_favorites"
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(channel, "Floating favorites panel", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val notification = if (Build.VERSION.SDK_INT >= 26)
            Notification.Builder(this, channel).setSmallIcon(android.R.drawable.ic_menu_view)
                .setContentTitle("FreeForm favorites panel").setContentText("Your floating favorites are ready").build()
        else Notification.Builder(this).setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("FreeForm favorites panel").build()
        startForeground(8, notification)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_TOGGLE) {
            if (panel != null) dismissPanel() else showPanel()
        }
        return START_NOT_STICKY
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun shape(color: Int, radius: Int, stroke: Int = 0): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (stroke != 0) setStroke(dp(1), stroke)
        }

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun showPanel() {
        if (panel != null) return
        closing = false
        if (!android.provider.Settings.canDrawOverlays(this)) { stopSelf(); return }
        wm = getSystemService(WINDOW_SERVICE) as WindowManager

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(0xF21B1D25.toInt(), 22, 0xFF51452B.toInt())
            elevation = dp(18).toFloat()
            clipToOutline = true
            setPadding(dp(14), dp(12), dp(14), dp(14))
        }
        panel = card

        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(2), 0, dp(8))
        }
        val heading = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        heading.addView(text("★  FAVORITES", 16f, 0xFFFFD166.toInt(), true))
        heading.addView(text("Drag this header to move the panel", 11f, 0xFFB8BECA.toInt()).apply {
            setPadding(0, dp(3), 0, 0)
        })
        header.addView(heading, LinearLayout.LayoutParams(0, -2, 1f))
        val close = TextView(this).apply {
            text = "✕"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = shape(0xFF343743.toInt(), 16)
            contentDescription = "Close favorites"
            setOnClickListener { dismissPanel() }
        }
        val minimize = windowControl("—", "Minimize panel") { toggleMinimize() }
        val maximize = windowControl("□", "Maximize or restore panel") { toggleMaximize() }
        header.addView(minimize, LinearLayout.LayoutParams(dp(38), dp(40)).apply { rightMargin = dp(5) })
        header.addView(maximize, LinearLayout.LayoutParams(dp(38), dp(40)).apply { rightMargin = dp(5) })
        header.addView(close, LinearLayout.LayoutParams(dp(40), dp(40)))
        card.addView(header)

        header.setOnTouchListener(object : View.OnTouchListener {
            var startX = 0f
            var startY = 0f
            var initialX = 0
            var initialY = 0
            override fun onTouch(v: View, event: MotionEvent): Boolean {
                val p = params ?: return false
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = event.rawX
                        startY = event.rawY
                        initialX = p.x
                        initialY = p.y
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val maxX = (resources.displayMetrics.widthPixels - card.width).coerceAtLeast(0)
                        val maxY = (resources.displayMetrics.heightPixels - card.height).coerceAtLeast(0)
                        p.x = (initialX + (event.rawX - startX).toInt()).coerceIn(0, maxX)
                        p.y = (initialY + (event.rawY - startY).toInt()).coerceIn(0, maxY)
                        try { wm?.updateViewLayout(card, p) } catch (_: Throwable) {}
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> return true
                }
                return false
            }
        })

        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            addView(list)
        }
        scrollContent = scroll
        card.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val bottomBar = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        bottomBar.addView(text("Tap to launch  •  Hold to remove", 10f, 0xFF969EAD.toInt()),
            LinearLayout.LayoutParams(0, -2, 1f))
        val grip = text("◢", 20f, 0xFFFFD166.toInt(), true).apply {
            gravity = Gravity.CENTER
            contentDescription = "Resize floating panel"
            background = shape(0xFF343743.toInt(), 10)
            setPadding(dp(9), dp(2), dp(9), dp(2))
        }
        resizeHandle = grip
        bottomBar.addView(grip, LinearLayout.LayoutParams(dp(42), dp(34)))
        card.addView(bottomBar)

        val width = (resources.displayMetrics.widthPixels - dp(28)).coerceAtMost(dp(390))
        val height = dp(430).coerceAtMost((resources.displayMetrics.heightPixels - dp(90)).coerceAtLeast(dp(240)))
        val lp = WindowManager.LayoutParams(
            width, height,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(14)
            y = dp(100)
            dimAmount = 0f
        }
        savedWidth = width
        savedHeight = height
        savedX = lp.x
        savedY = lp.y
        grip.setOnTouchListener(object : View.OnTouchListener {
            var downX = 0f
            var downY = 0f
            var startWidth = 0
            var startHeight = 0
            override fun onTouch(v: View, event: MotionEvent): Boolean {
                val p = params ?: return false
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        startWidth = p.width
                        startHeight = p.height
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (minimized) return true
                        maximized = false
                        val maxWidth = (resources.displayMetrics.widthPixels - dp(16)).coerceAtLeast(dp(220))
                        val maxHeight = (resources.displayMetrics.heightPixels - dp(64)).coerceAtLeast(dp(220))
                        p.width = (startWidth + (event.rawX - downX).toInt()).coerceIn(dp(220), maxWidth)
                        p.height = (startHeight + (event.rawY - downY).toInt()).coerceIn(dp(190), maxHeight)
                        savedWidth = p.width
                        savedHeight = p.height
                        try { wm?.updateViewLayout(card, p) } catch (_: Throwable) {}
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> return true
                }
                return false
            }
        })
        params = lp
        try {
            wm?.addView(card, lp)
            card.alpha = 0f
            card.scaleX = .94f
            card.scaleY = .94f
            card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(190)
                .setInterpolator(DecelerateInterpolator()).start()
            populate(list)
        } catch (_: Throwable) { stopSelf() }
    }

    private fun windowControl(symbol: String, description: String, action: () -> Unit) =
        TextView(this).apply {
            text = symbol
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = shape(0xFF343743.toInt(), 12)
            contentDescription = description
            setOnClickListener { action() }
        }

    private fun toggleMinimize() {
        val p = params ?: return
        val content = scrollContent ?: return
        val grip = resizeHandle ?: return
        if (!minimized) {
            savedWidth = p.width
            savedHeight = p.height
            minimized = true
            content.visibility = View.GONE
            (grip.parent as? View)?.visibility = View.GONE
            p.height = dp(68)
        } else {
            minimized = false
            content.visibility = View.VISIBLE
            (grip.parent as? View)?.visibility = View.VISIBLE
            p.width = savedWidth.coerceAtLeast(dp(220))
            p.height = savedHeight.coerceAtLeast(dp(190))
        }
        val view = panel ?: return
        try { wm?.updateViewLayout(view, p) } catch (_: Throwable) {}
    }

    private fun toggleMaximize() {
        val p = params ?: return
        if (minimized) toggleMinimize()
        val view = panel ?: return
        if (!maximized) {
            savedWidth = p.width
            savedHeight = p.height
            savedX = p.x
            savedY = p.y
            p.width = (resources.displayMetrics.widthPixels - dp(16)).coerceAtLeast(dp(220))
            p.height = (resources.displayMetrics.heightPixels - dp(64)).coerceAtLeast(dp(220))
            p.x = dp(8)
            p.y = dp(24)
            maximized = true
        } else {
            p.width = savedWidth.coerceAtLeast(dp(220))
            p.height = savedHeight.coerceAtLeast(dp(190))
            p.x = savedX.coerceAtLeast(0)
            p.y = savedY.coerceAtLeast(0)
            maximized = false
        }
        try { wm?.updateViewLayout(view, p) } catch (_: Throwable) {}
    }

    private fun populate(list: LinearLayout) {
        list.removeAllViews()
        val pm = packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val favorites = FavoritesStore.packages(this)
        val entries = pm.queryIntentActivities(launcher, PackageManager.MATCH_ALL).mapNotNull { info ->
            val ai = info.activityInfo ?: return@mapNotNull null
            if (ai.packageName !in favorites || ai.packageName == packageName) return@mapNotNull null
            Entry(info.loadLabel(pm).toString(), ai.packageName, ai.name)
        }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }

        if (entries.isEmpty()) {
            list.addView(text("No favorites yet.\nOpen FreeForm Launcher and tap ☆ beside an app.", 14f, 0xFFE1E4EC.toInt()).apply {
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(28), dp(12), dp(28))
            })
            return
        }

        entries.forEach { app ->
            val row = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = shape(0xFF292C36.toInt(), 14)
                setPadding(dp(10), dp(8), dp(12), dp(8))
            }
            val icon = ImageView(this).apply {
                setImageDrawable(pm.getApplicationIcon(app.packageName))
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            row.addView(icon, LinearLayout.LayoutParams(dp(38), dp(38)).apply { rightMargin = dp(12) })
            row.addView(text(app.label, 14f, Color.WHITE, true), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(text("↗", 20f, 0xFFFFD166.toInt(), true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(dp(30), dp(42)))
            row.setOnClickListener { launch(app) }
            row.setOnLongClickListener {
                FavoritesStore.remove(this, app.packageName)
                populate(list)
                Toast.makeText(this, "Removed ${app.label}", Toast.LENGTH_SHORT).show()
                true
            }
            list.addView(row, LinearLayout.LayoutParams(-1, dp(58)).apply { bottomMargin = dp(7) })
        }
    }

    private fun launch(app: Entry) {
        if (!ShizukuBridge.binderConnected() || !ShizukuBridge.permissionGranted()) {
            Toast.makeText(this, "Shizuku is not connected or authorized. Open FreeForm Launcher to fix it.", Toast.LENGTH_LONG).show()
            dismissPanel()
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        Thread {
            val result = ShizukuBridge.launchFreeform(app.packageName, app.activity)
            android.os.Handler(mainLooper).post {
                Toast.makeText(this, result, Toast.LENGTH_LONG).show()
                // Keep the overlay launcher open so it can be moved or used again.
                // Touches outside this non-modal window continue to reach the app underneath.
            }
        }.start()
    }

    private fun dismissPanel() {
        if (closing) return
        closing = true
        val view = panel
        if (view == null) { stopSelf(); return }
        view.animate().alpha(0f).scaleX(.94f).scaleY(.94f).setDuration(140)
            .withEndAction { stopSelf() }.start()
    }

    override fun onDestroy() {
        panel?.let { try { wm?.removeView(it) } catch (_: Throwable) {} }
        panel = null
        scrollContent = null
        resizeHandle = null
        params = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}