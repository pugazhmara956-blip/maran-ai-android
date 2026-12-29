package com.maran.ai.crash

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

/**
 * CrashLogger: Intercepts all uncaught exceptions on startup and runtime,
 * saves the full diagnostic trace to disk and SharedPreferences,
 * and launches CrashActivity in an independent process so MARAN AI never silently closes.
 */
object CrashLogger {
    private const val TAG = "CrashLogger"
    private const val PREFS_NAME = "maran_crash_prefs"
    private const val KEY_LAST_CRASH = "last_crash_trace"
    private const val KEY_LAST_CRASH_TIME = "last_crash_time"
    private const val FILE_NAME = "last_crash.txt"

    @Volatile
    private var isHandlerInstalled = false

    fun install(app: Application) {
        if (isHandlerInstalled) return
        isHandlerInstalled = true

        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                Log.e(TAG, "FATAL CRASH on thread ${thread.name}: ${throwable.message}", throwable)
                reportCrash(app, throwable, thread.name)
            } catch (t: Throwable) {
                Log.e(TAG, "Error in CrashLogger itself: ${t.message}", t)
            } finally {
                // If CrashActivity couldn't be launched, fallback to default handler
                defaultHandler?.uncaughtException(thread, throwable)
                    ?: run {
                        Process.killProcess(Process.myPid())
                        exitProcess(10)
                    }
            }
        }
    }

    fun reportCrash(context: Context, throwable: Throwable, threadName: String = Thread.currentThread().name) {
        val stackTrace = getFormattedCrashDetails(throwable, threadName)

        // 1. Save to internal file
        try {
            val file = File(context.filesDir, FILE_NAME)
            file.writeText(stackTrace)
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to write crash log file: ${e.message}", e)
        }

        // 2. Save to SharedPreferences
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putString(KEY_LAST_CRASH, stackTrace)
                .putLong(KEY_LAST_CRASH_TIME, System.currentTimeMillis())
                .commit()
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to save crash to SharedPreferences: ${e.message}", e)
        }

        // 3. Launch CrashActivity in separate task
        try {
            val intent = Intent(context, CrashActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                putExtra(CrashActivity.EXTRA_CRASH_TRACE, stackTrace)
            }
            context.startActivity(intent)

            // Allow time for Intent to be dispatched before terminating the crashed process
            Thread.sleep(300)
            Process.killProcess(Process.myPid())
            exitProcess(10)
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to launch CrashActivity: ${e.message}", e)
        }
    }

    fun getFormattedCrashDetails(throwable: Throwable, threadName: String = "main"): String {
        val sw = StringWriter()
        val pw = PrintWriter(sw)
        throwable.printStackTrace(pw)
        val stackTraceString = sw.toString()

        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
        val dateString = sdf.format(Date())

        return buildString {
            appendLine("=== MARAN AI STARTUP & RUNTIME CRASH REPORT ===")
            appendLine("Timestamp: $dateString")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            appendLine("Android OS: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Fingerprint: ${Build.FINGERPRINT}")
            appendLine("Thread: $threadName")
            appendLine("Exception: ${throwable.javaClass.name}")
            appendLine("Message: ${throwable.localizedMessage ?: "No message"}")
            appendLine("----------------- STACK TRACE -----------------")
            appendLine(stackTraceString)
            appendLine("---------------- CAUSE HIERARCHY --------------")
            var cause: Throwable? = throwable.cause
            var level = 1
            while (cause != null) {
                appendLine("[$level] Caused by: ${cause.javaClass.name}: ${cause.message}")
                cause = cause.cause
                level++
            }
            appendLine("===============================================")
        }
    }

    fun getLastCrash(context: Context): String? {
        return try {
            val file = File(context.filesDir, FILE_NAME)
            if (file.exists() && file.length() > 0) {
                file.readText()
            } else {
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.getString(KEY_LAST_CRASH, null)
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun clearLastCrash(context: Context) {
        try {
            val file = File(context.filesDir, FILE_NAME)
            if (file.exists()) file.delete()
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().clear().apply()
        } catch (_: Throwable) {}
    }
}
