package dev.freeform.launcher

import android.app.Activity
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

object ShizukuBridge {
    private const val REQUEST_CODE = 4201

    fun isAvailable(): Boolean = try {
        Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) { false }

    fun request(activity: Activity) {
        try {
            if (Shizuku.pingBinder()) Shizuku.requestPermission(REQUEST_CODE)
        } catch (_: Throwable) { }
    }

    fun launchFreeform(pkg: String, activityClass: String): String {
        return try {
            if (!Shizuku.pingBinder()) return "Shizuku service is not running."
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) return "Grant Shizuku permission, then try again."
            val component = "$pkg/$activityClass"
            val process = Shizuku.newProcess(arrayOf("sh", "-c", "am start --windowingMode 5 -n '$component'"), null, null)
            val output = process.inputStream.bufferedReader().readText()
            val error = process.errorStream.bufferedReader().readText()
            val code = process.waitFor()
            if (code == 0) "Freeform launch command accepted. Check whether the app is actually windowed. $output $error".trim()
            else "Android rejected the freeform request (exit $code). $error".trim()
        } catch (t: Throwable) {
            "Freeform attempt failed: ${t.message}"
        }
    }
}
