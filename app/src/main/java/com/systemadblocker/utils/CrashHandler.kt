package com.systemadblocker.utils

import android.content.Context
import android.content.Intent
import android.os.Process
import timber.log.Timber
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.*

/**
 * Global crash handler for catching and reporting crashes
 */
class CrashHandler private constructor(
    private val context: Context
) : Thread.UncaughtExceptionHandler {

    private val defaultHandler: Thread.UncaughtExceptionHandler? = Thread.getDefaultUncaughtExceptionHandler()

    companion object {
        @Volatile
        private var INSTANCE: CrashHandler? = null
        
        fun initialize(context: Context) {
            if (INSTANCE == null) {
                INSTANCE = CrashHandler(context.applicationContext)
                Thread.setDefaultUncaughtExceptionHandler(INSTANCE!!)
                Timber.d("CrashHandler initialized")
            }
        }
        
        fun getInstance(): CrashHandler? = INSTANCE
    }

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        try {
            // Log the crash
            val crashInfo = generateCrashReport(thread, throwable)
            Timber.e("CRASH DETECTED:\n$crashInfo")
            
            // Save crash report to file
            saveCrashReport(crashInfo)
            
            // Enable safe mode for next startup
            enableSafeMode()
            
        } catch (e: Exception) {
            Timber.e(e, "Error in crash handler")
        } finally {
            // Call the default handler
            defaultHandler?.uncaughtException(thread, throwable)
            
            // Kill the process
            Process.killProcess(Process.myPid())
            System.exit(10)
        }
    }

    private fun generateCrashReport(thread: Thread, throwable: Throwable): String {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        val deviceInfo = getDeviceInfo()
        
        val stackTrace = StringWriter()
        throwable.printStackTrace(PrintWriter(stackTrace))
        
        return buildString {
            appendLine("=== CRASH REPORT ===")
            appendLine("Timestamp: $timestamp")
            appendLine("Thread: ${thread.name}")
            appendLine("Device Info:")
            deviceInfo.forEach { (key, value) ->
                appendLine("  $key: $value")
            }
            appendLine("Exception: ${throwable.javaClass.simpleName}")
            appendLine("Message: ${throwable.message}")
            appendLine("Stack Trace:")
            appendLine(stackTrace.toString())
            appendLine("=== END CRASH REPORT ===")
        }
    }

    private fun getDeviceInfo(): Map<String, String> {
        return try {
            mapOf(
                "Manufacturer" to android.os.Build.MANUFACTURER,
                "Model" to android.os.Build.MODEL,
                "Android Version" to android.os.Build.VERSION.RELEASE,
                "SDK Version" to android.os.Build.VERSION.SDK_INT.toString(),
                "App Version" to getAppVersion(),
                "Available Memory" to getAvailableMemory(),
                "Used Memory" to getUsedMemory()
            )
        } catch (e: Exception) {
            mapOf("Error" to "Failed to get device info: ${e.message}")
        }
    }

    private fun getAppVersion(): String {
        return try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            "${packageInfo.versionName} (${packageInfo.longVersionCode})"
        } catch (e: Exception) {
            "Unknown"
        }
    }

    private fun getAvailableMemory(): String {
        return try {
            val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            val memoryInfo = android.app.ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(memoryInfo)
            "${memoryInfo.availMem / (1024 * 1024)} MB"
        } catch (e: Exception) {
            "Unknown"
        }
    }

    private fun getUsedMemory(): String {
        return try {
            val runtime = Runtime.getRuntime()
            val usedMemory = runtime.totalMemory() - runtime.freeMemory()
            "${usedMemory / (1024 * 1024)} MB"
        } catch (e: Exception) {
            "Unknown"
        }
    }

    private fun saveCrashReport(crashInfo: String) {
        try {
            val filename = "crash_${System.currentTimeMillis()}.txt"
            val file = java.io.File(context.getExternalFilesDir(null), filename)
            
            java.io.FileWriter(file).use { writer ->
                writer.write(crashInfo)
                writer.flush()
            }
            
            Timber.d("Crash report saved to: ${file.absolutePath}")
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to save crash report")
        }
    }

    private fun enableSafeMode() {
        try {
            val preferences = context.getSharedPreferences("crash_handler", Context.MODE_PRIVATE)
            preferences.edit()
                .putBoolean("safe_mode_enabled", true)
                .putLong("crash_timestamp", System.currentTimeMillis())
                .apply()
            
            Timber.d("Safe mode enabled for next startup")
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to enable safe mode")
        }
    }

    /**
     * Check if safe mode should be enabled
     */
    fun shouldEnableSafeMode(): Boolean {
        return try {
            val preferences = context.getSharedPreferences("crash_handler", Context.MODE_PRIVATE)
            val safeModeEnabled = preferences.getBoolean("safe_mode_enabled", false)
            val crashTimestamp = preferences.getLong("crash_timestamp", 0)
            
            // Enable safe mode if crash occurred within last 5 minutes
            val now = System.currentTimeMillis()
            safeModeEnabled && (now - crashTimestamp) < 5 * 60 * 1000
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to check safe mode status")
            false
        }
    }

    /**
     * Clear safe mode flag
     */
    fun clearSafeMode() {
        try {
            val preferences = context.getSharedPreferences("crash_handler", Context.MODE_PRIVATE)
            preferences.edit()
                .remove("safe_mode_enabled")
                .remove("crash_timestamp")
                .apply()
            
            Timber.d("Safe mode flag cleared")
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to clear safe mode")
        }
    }

    /**
     * Get recent crash reports
     */
    fun getRecentCrashReports(limit: Int = 5): List<String> {
        return try {
            val crashDir = context.getExternalFilesDir(null)
            val crashFiles = crashDir?.listFiles { file ->
                file.name.startsWith("crash_") && file.name.endsWith(".txt")
            }?.sortedByDescending { it.lastModified() }?.take(limit) ?: emptyList()
            
            crashFiles.map { file ->
                file.readText()
            }
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to get crash reports")
            emptyList()
        }
    }
}
