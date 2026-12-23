// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import android.app.Application
import android.content.Context
import android.os.Build
import java.io.File

/** When the app stops on an error, what happened is kept in the app's own private
 *  storage (nothing is sent anywhere) and shown once at the next start, so it can be
 *  copied into a bug report. */
object CrashLog {
    private fun file(c: Context) = File(c.filesDir, "last-crash.txt")

    fun install(app: Application) {
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                file(app).writeText("Phosphor U ${app.packageManager
                    .getPackageInfo(app.packageName, 0).versionName} on Android " +
                    "${Build.VERSION.RELEASE} (${Build.MODEL}), thread ${t.name}\n\n" +
                    e.stackTraceToString().take(12_000))
            } catch (_: Throwable) {}
            before?.uncaughtException(t, e)
        }
    }

    /** The last crash, once (it is deleted as it is read). */
    fun take(c: Context): String? {
        val f = file(c)
        if (!f.exists()) return ended(c)
        ended(c)  // the same stop, seen by Android: not told twice
        return try { f.readText().also { f.delete() } } catch (_: Exception) { null }
    }

    /** Some stops never reach the handler above: the engines' own code failing, or Android
     *  taking the memory back. Android remembers why; asked here, on the phone, and told
     *  once. Being closed in the background is normal and isn't mentioned. */
    private fun ended(c: Context): String? = try {
        val am = c.getSystemService(android.app.ActivityManager::class.java)
        val last = am.getHistoricalProcessExitReasons(c.packageName, 0, 1).firstOrNull()
        val seen = File(c.filesDir, "last-exit.txt")
        val known = if (seen.exists()) seen.readText().toLongOrNull() ?: 0L else 0L
        if (last == null || last.timestamp <= known) null else {
            seen.writeText(last.timestamp.toString())
            val onScreen = last.importance <= android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
            val why = when (last.reason) {
                android.app.ApplicationExitInfo.REASON_CRASH_NATIVE -> "an engine's own code failed"
                android.app.ApplicationExitInfo.REASON_LOW_MEMORY -> "Android ran out of memory and closed it. A smaller model, or less context in Settings, helps"
                android.app.ApplicationExitInfo.REASON_ANR -> "it stopped responding, and was closed"
                else -> null
            }
            if (why == null || !onScreen) null else "$why.\n\nPhosphor U ${BuildConfig.VERSION_NAME} on Android " +
                "${Build.VERSION.RELEASE} (${Build.MODEL})\n${last.description.orEmpty()}"
        }
    } catch (_: Exception) { null }
}

class UApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
    }
}
