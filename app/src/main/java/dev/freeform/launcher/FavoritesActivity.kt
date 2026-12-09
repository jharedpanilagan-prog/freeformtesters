package dev.freeform.launcher

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.*

class FavoritesActivity : Activity() {
    private data class FavoriteApp(val label: String, val packageName: String, val activity: String)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = 0xFF111218.toInt()
        window.navigationBarColor = 0xFF111218.toInt()
        window.setBackgroundDrawableResource(android.R.color.transparent)

        val outer = FrameLayout(this).apply {
            setBackgroundColor(0xCC08090D.toInt())
            setPadding(18, 24, 18, 24)
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 18)
            setBackgroundColor(0xFF1B1D25.toInt())
        }
        val heading = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        heading.addView(TextView(this).apply {
            text = "★  FAVORITE APPS"
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFFFFC94A.toInt())
        }, LinearLayout.LayoutParams(0, -2, 1f))
        heading.addView(Button(this).apply {
            text = "✕"
            isAllCaps = false
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(48, 48))
        panel.addView(heading)
        panel.addView(TextView(this).apply {
            text = "Tap an app to launch it floating. Long-press a favorite to remove it."
            textSize = 12f
            setTextColor(0xFFB9BECA.toInt())
            setPadding(0, 4, 0, 14)
        })
        val appList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { addView(appList) }
        panel.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        panel.addView(Button(this).apply {
            text = "Open FreeForm Launcher"
            isAllCaps = false
            setOnClickListener { startActivity(Intent(this@FavoritesActivity, MainActivity::class.java)); finish() }
        })
        outer.addView(panel, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        setContentView(outer)

        val pm = packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val all = pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
        val favorites = FavoritesStore.packages(this)
        val entries = all.mapNotNull { info ->
            val ai = info.activityInfo ?: return@mapNotNull null
            if (!favorites.contains(ai.packageName)) return@mapNotNull null
            FavoriteApp(info.loadLabel(pm).toString(), ai.packageName, ai.name)
        }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }

        if (entries.isEmpty()) {
            appList.addView(TextView(this).apply {
                text = "No favorites yet. Open the launcher and tap ☆ beside an app."
                textSize = 14f
                setTextColor(0xFFE0E2E8.toInt())
                setPadding(4, 22, 4, 22)
            })
        } else entries.forEach { app ->
            val row = TextView(this).apply {
                text = "▶   ${app.label}\n      Tap to launch  •  Long-press to remove"
                textSize = 15f
                setTextColor(0xFFFFFFFF.toInt())
                setPadding(14, 14, 14, 14)
                setBackgroundColor(0xFF292C36.toInt())
                setOnClickListener { launch(app) }
                setOnLongClickListener {
                    FavoritesStore.remove(this@FavoritesActivity, app.packageName)
                    Toast.makeText(this@FavoritesActivity, "Removed ${app.label}", Toast.LENGTH_SHORT).show()
                    recreate()
                    true
                }
            }
            appList.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 })
        }
    }

    private fun launch(app: FavoriteApp) {
        if (!ShizukuBridge.binderConnected() || !ShizukuBridge.permissionGranted()) {
            Toast.makeText(this, "Open FreeForm Launcher and check Shizuku permission.", Toast.LENGTH_LONG).show()
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }
        Thread {
            val result = ShizukuBridge.launchFreeform(app.packageName, app.activity)
            runOnUiThread { Toast.makeText(this, result, Toast.LENGTH_LONG).show() }
        }.start()
    }
}
