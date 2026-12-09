package dev.freeform.launcher

import android.app.Activity
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

object ShizukuBridge {
    private const val REQUEST_CODE = 4201

    fun binderConnected(): Boolean = try {
        Shizuku.pingBinder()
    } catch (_: Throwable) { false }

    fun permissionGranted(): Boolean = try {
        binderConnected() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) { false }

    fun request(activity: Activity) {
        try {
            if (binderConnected() && !permissionGranted()) Shizuku.requestPermission(REQUEST_CODE)
        } catch (_: Throwable) { }
    }

    fun launchFreeform(pkg: String, activityClass: String): String {
        return try {
            if (!binderConnected()) return "Shizuku binder is disconnected. Open Shizuku and start its service."
            if (!permissionGranted()) return "Shizuku permission is not granted to FreeForm Launcher."

            // Ask Android to enable its built-in freeform/resizable-activity support.
            // These are best-effort system settings: some ROMs ignore them or require a reboot.
            val component = "${pkg}/${activityClass}"
            val script = """
                settings put global enable_freeform_support 1
                settings put global force_resizable_activities 1
                am start --windowingMode 5 -n '$component'
            """.trimIndent()
            val process = Shizuku.newProcess(arrayOf("sh", "-c", script), null, null)
            val output = process.inputStream.bufferedReader().readText()
            val error = process.errorStream.bufferedReader().readText()
            val code = process.waitFor()
            if (code == 0) "Freeform request sent. If Android supports freeform on this ROM, the app should open in a movable/resizable window. $output $error".trim()
            else "Android rejected the freeform request (exit $code). $error".trim()
        } catch (t: Throwable) {
            "Shizuku launch failed: ${t.javaClass.simpleName}: ${t.message}"
        }
    }
}
