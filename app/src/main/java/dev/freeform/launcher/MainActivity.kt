package dev.freeform.launcher

import android.app.Activity
import android.app.AppOpsManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*

class MainActivity : Activity() {
    private data class AppEntry(val label: String, val packageName: String, val className: String)
    private var selected: AppEntry? = null
    private lateinit var status: TextView
    private lateinit var list: LinearLayout
    private var apps: List<AppEntry> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "FreeForm Launcher"
        window.statusBarColor = 0xFF101116.toInt()
        window.navigationBarColor = 0xFF101116.toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 22, 18, 16)
            setBackgroundColor(0xFF101116.toInt())
        }
        root.addView(label("FREEFORM", 12f, 0xFFFFC94A.toInt()).apply { letterSpacing = .18f })
        root.addView(label("Your apps, floating.", 26f, 0xFFFFFFFF.toInt()).apply {
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 4, 0, 2)
        })
        root.addView(label("Choose an app, then launch it in a freeform window.", 13f, 0xFFADB3C0.toInt()))
        status = label("Shizuku: checking…", 12f, 0xFFFFD166.toInt()).apply {
            setPadding(12, 10, 12, 10)
            setBackgroundColor(0xFF242630.toInt())
        }
        val statusParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 14; bottomMargin = 12 }
        root.addView(status, statusParams)

        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(actionButton("Launch floating", true) { launchSelected(true) }, LinearLayout.LayoutParams(0, 50, 1f).apply { rightMargin = 6 })
        actions.addView(actionButton("Launch normal", false) { launchSelected(false) }, LinearLayout.LayoutParams(0, 50, 1f).apply { leftMargin = 6 })
        root.addView(actions)
        root.addView(actionButton("★  Manage favorite apps", false) {
            startActivity(Intent(this, FavoritesActivity::class.java))
        }.apply { setTextColor(0xFFFFD166.toInt()) })
        root.addView(actionButton("●  Enable floating circle", false) { enableBubble() })
        root.addView(actionButton("Authorize Shizuku", false) {
            if (!ShizukuBridge.binderConnected()) toast("Start Shizuku service first.")
            else if (ShizukuBridge.permissionGranted()) toast("Shizuku is already authorized.")
            else {
                ShizukuBridge.request(this)
                toast("Approve FreeForm Launcher in the Shizuku permission prompt.")
            }
        })
        root.addView(label("ALL APPS  ·  Tap a row to select, ★ to favorite", 11f, 0xFFADB3C0.toInt()).apply {
            setPadding(2, 18, 2, 8)
            typeface = Typeface.DEFAULT_BOLD
        })
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(list) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        updateShizukuStatus()
        populateApps()
        if (ShizukuBridge.binderConnected() && !ShizukuBridge.permissionGranted()) {
            ShizukuBridge.request(this)
        }
    }

    private fun label(value: String, size: Float, color: Int) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
    }

    private fun actionButton(value: String, primary: Boolean, action: () -> Unit) = Button(this).apply {
        text = value
        textSize = 13f
        isAllCaps = false
        setTextColor(if (primary) 0xFF17130A.toInt() else 0xFFFFFFFF.toInt())
        backgroundTintList = android.content.res.ColorStateList.valueOf(if (primary) 0xFFFFC94A.toInt() else 0xFF292C36.toInt())
        minHeight = 48
        setOnClickListener { action() }
    }

    private fun populateApps() {
        list.removeAllViews()
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .mapNotNull { info ->
                val ai = info.activityInfo ?: return@mapNotNull null
                if (ai.packageName == packageName) return@mapNotNull null
                AppEntry(info.loadLabel(pm).toString(), ai.packageName, ai.name)
            }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }

        apps.forEach { app ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(12, 7, 8, 7)
                setBackgroundColor(if (selected?.packageName == app.packageName) 0xFF3B301A.toInt() else 0xFF20232C.toInt())
            }
            val appText = TextView(this).apply {
                text = (if (selected?.packageName == app.packageName) "✓  " else "") + app.label + "\n" + app.packageName
                textSize = 14f
                setTextColor(0xFFFFFFFF.toInt())
                setPadding(2, 7, 2, 7)
                maxLines = 2
                setOnClickListener { selected = app; populateApps() }
            }
            row.addView(appText, LinearLayout.LayoutParams(0, -2, 1f))
            val favorite = TextView(this).apply {
                text = if (FavoritesStore.contains(this@MainActivity, app.packageName)) "★" else "☆"
                textSize = 25f
                gravity = Gravity.CENTER
                setTextColor(0xFFFFC94A.toInt())
                setPadding(12, 4, 12, 4)
                contentDescription = "Toggle favorite"
                setOnClickListener {
                    FavoritesStore.toggle(this@MainActivity, app.packageName)
                    populateApps()
                }
            }
            row.addView(favorite, LinearLayout.LayoutParams(48, 48))
            list.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 7 })
        }
        val shizukuState = when {
            !ShizukuBridge.binderConnected() -> "Shizuku disconnected"
            !ShizukuBridge.permissionGranted() -> "Shizuku permission missing"
            else -> "Shizuku connected + authorized"
        }
        status.text = "Found ${apps.size} apps  •  $shizukuState\n${overlayStatus()}"
    }

    private fun launchSelected(freeform: Boolean) {
        val app = selected
        if (app == null) { toast("Select an app first"); return }
        if (!freeform) {
            packageManager.getLaunchIntentForPackage(app.packageName)?.let { startActivity(it) } ?: toast("No launch activity")
            return
        }
        launchFloating(app.packageName, app.className)
    }

    private fun launchFloating(pkg: String, activityClass: String) {
        if (!ShizukuBridge.binderConnected()) {
            status.text = "Shizuku binder disconnected. Start Shizuku's service."
            return
        }
        if (!ShizukuBridge.permissionGranted()) {
            status.text = "Shizuku permission missing. Requesting…"
            ShizukuBridge.request(this)
            return
        }
        Thread {
            val result = ShizukuBridge.launchFreeform(pkg, activityClass)
            runOnUiThread { status.text = result; toast(result) }
        }.start()
    }

    private fun enableBubble() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        startForegroundService(Intent(this, FloatingBubbleService::class.java))
        toast("Floating bubble enabled")
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) updateShizukuStatus()
    }

    private fun overlayStatus(): String {
        val appOps = getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, Process.myUid(), packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, Process.myUid(), packageName)
        }
        val modeName = when (mode) {
            AppOpsManager.MODE_ALLOWED -> "ALLOWED"
            AppOpsManager.MODE_IGNORED -> "IGNORED"
            AppOpsManager.MODE_ERRORED -> "ERRORED"
            AppOpsManager.MODE_DEFAULT -> "DEFAULT"
            AppOpsManager.MODE_FOREGROUND -> "FOREGROUND"
            else -> "UNKNOWN($mode)"
        }
        return "Overlay: ${if (Settings.canDrawOverlays(this)) "GRANTED" else "NOT GRANTED"} • App-op: $modeName"
    }

    private fun updateShizukuStatus() {
        status.text = when {
            !ShizukuBridge.binderConnected() -> "Shizuku: service disconnected"
            !ShizukuBridge.permissionGranted() -> "Shizuku: connected • permission missing"
            else -> "Shizuku: connected • permission granted"
        } + "\n" + overlayStatus()
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}
