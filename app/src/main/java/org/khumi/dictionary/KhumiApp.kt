package org.khumi.dictionary

import android.app.Application
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Saves the error when the app closes because of a crash, so the next start can show it
 * (the user sends a screenshot and the problem can be fixed).
 */
class KhumiApp : Application() {
    override fun onCreate() {
        super.onCreate()
        safeMode = crashFile(this).exists() || getSharedPreferences("safe", MODE_PRIVATE).getBoolean("still", false)
        if (crashFile(this).exists()) getSharedPreferences("safe", MODE_PRIVATE).edit().putBoolean("still", true).apply()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val sw = StringWriter()
                error.printStackTrace(PrintWriter(sw))
                val info = packageManager.getPackageInfo(packageName, 0)
                crashFile(this).writeText(
                    "App ${info.versionName} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · " +
                        "${Build.MANUFACTURER} ${Build.MODEL}\n\n" + sw.toString().take(6000),
                )
            }
            previous?.uncaughtException(thread, error)
        }
    }

    companion object {
        /** True after the app closed because of an error: moving pictures are then shown still. */
        var safeMode = false
        fun crashFile(app: android.content.Context) = File(app.filesDir, "last_crash.txt")
    }
}
