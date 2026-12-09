package dev.freeform.launcher

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.*

class MainActivity : Activity() {
    private data class AppEntry(val label: String, val packageName: String, val className: String)
    private var selected: AppEntry? = null
    private lateinit var status: TextView
    private lateinit var list: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "FreeForm Launcher"
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 24, 20, 20)
            setBackgroundColor(0xFF090B0F.toInt())
        }
        fun text(value: String, size: Float, color: Int = 0xFFFFFFFF.toInt()) = TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
        }
        root.addView(text("FreeForm Launcher", 25f, 0xFFFFC94A.toInt()).apply {
            typeface = Typeface.DEFAULT_BOLD
        })
        root.addView(text("Choose an installed app", 14f, 0xFFB9C2D0.toInt()))
        status = text("Shizuku: checking…", 13f, 0xFFFFD166.toInt())
        root.addView(status)
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        controls.addView(button("Launch floating") { launchSelected(true) }, LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(button("Launch normal") { launchSelected(false) }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(controls)
        root.addView(button("Enable floating bubble") { enableBubble() })
        root.addView(button("Refresh app list") { populateApps() })
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { addView(list) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        updateShizukuStatus()
        populateApps()
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        setOnClickListener { action() }
    }

    private fun populateApps() {
        list.removeAllViews()
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .mapNotNull { info ->
                val ai = info.activityInfo ?: return@mapNotNull null
                if (ai.packageName == packageName) return@mapNotNull null
                AppEntry(info.loadLabel(pm).toString(), ai.packageName, ai.name)
            }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
        apps.forEach { app ->
            val row = TextView(this).apply {
                text = (if (selected?.packageName == app.packageName) "✓  " else "") + app.label + "\n" + app.packageName
                textSize = 15f
                setTextColor(0xFFFFFFFF.toInt())
                setPadding(14, 13, 14, 13)
                setBackgroundColor(if (selected?.packageName == app.packageName) 0xFF3B301A.toInt() else 0xFF1A202B.toInt())
                setOnClickListener { selected = app; populateApps() }
            }
            list.addView(row, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 5 })
        }
        val shizukuState = when {
            !ShizukuBridge.binderConnected() -> "Shizuku disconnected"
            !ShizukuBridge.permissionGranted() -> "Shizuku permission missing"
            else -> "Shizuku connected + authorized"
        }
        status.text = "Found ${apps.size} apps • $shizukuState"
    }

    private fun launchSelected(freeform: Boolean) {
        val app = selected
        if (app == null) { toast("Select an app first"); return }
        if (!freeform) {
            val launch = packageManager.getLaunchIntentForPackage(app.packageName)
            if (launch != null) startActivity(launch) else toast("No launch activity")
            return
        }
        if (!ShizukuBridge.binderConnected()) {
            status.text = "Shizuku binder is disconnected. Open Shizuku and start its service."
            return
        }
        if (!ShizukuBridge.permissionGranted()) {
            status.text = "Shizuku permission is missing. Requesting permission…"
            ShizukuBridge.request(this)
            return
        }
        Thread {
            val result = ShizukuBridge.launchFreeform(app.packageName, app.className)
            runOnUiThread {
                status.text = result
                toast(result)
            }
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

    private fun updateShizukuStatus() {
        status.text = when {
            !ShizukuBridge.binderConnected() -> "Shizuku: service disconnected"
            !ShizukuBridge.permissionGranted() -> "Shizuku: connected • permission missing"
            else -> "Shizuku: connected • permission granted"
        }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}