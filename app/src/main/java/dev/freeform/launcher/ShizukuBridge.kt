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
            val component = "$pkg/$activityClass"
            val process = Shizuku.newProcess(arrayOf("sh", "-c", "am start --windowingMode 5 -n '$component'"), null, null)
            val output = process.inputStream.bufferedReader().readText()
            val error = process.errorStream.bufferedReader().readText()
            val code = process.waitFor()
            if (code == 0) "Freeform launch command accepted. $output $error".trim()
            else "Android rejected the freeform request (exit $code). $error".trim()
        } catch (t: Throwable) {
            "Shizuku launch failed: ${t.javaClass.simpleName}: ${t.message}"
        }
    }
}
