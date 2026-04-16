package com.lsposed.adblocker.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * Manages application preferences and settings
 */
class PreferencesManager(context: Context) {
    
    private val sharedPreferences: SharedPreferences = 
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    
    companion object {
        private const val PREFS_NAME = "adblocker_prefs"
        private const val KEY_BLOCKED_APPS = "blocked_apps"
        private const val KEY_AUTO_UPDATE = "auto_update_enabled"
        private const val KEY_DEBUG_MODE = "debug_mode"
        private const val KEY_ML_DETECTION = "ml_detection_enabled"
        private const val KEY_BLOCK_INTERSTITIALS = "block_interstitials"
        private const val KEY_BLOCK_BANNERS = "block_banners"
        private const val KEY_BLOCK_NATIVE = "block_native"
        private const val KEY_BLOCK_VIDEO = "block_video"
        private const val KEY_TOTAL_ADS_BLOCKED = "total_ads_blocked"
        private const val KEY_FIRST_RUN = "first_run"
        private const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
        private const val KEY_LOG_LEVEL = "log_level"
        private const val KEY_WHITELIST = "whitelist_apps"
    }
    
    // App blocking preferences
    fun getBlockedApps(): Set<String> {
        return sharedPreferences.getStringSet(KEY_BLOCKED_APPS, emptySet()) ?: emptySet()
    }
    
    fun setAppBlocked(packageName: String, isBlocked: Boolean) {
        val currentBlocked = getBlockedApps().toMutableSet()
        if (isBlocked) {
            currentBlocked.add(packageName)
        } else {
            currentBlocked.remove(packageName)
        }
        sharedPreferences.edit { putStringSet(KEY_BLOCKED_APPS, currentBlocked) }
    }
    
    fun isAppBlocked(packageName: String): Boolean {
        return getBlockedApps().contains(packageName)
    }
    
    // Whitelist preferences
    fun getWhitelistedApps(): Set<String> {
        return sharedPreferences.getStringSet(KEY_WHITELIST, emptySet()) ?: emptySet()
    }
    
    fun setAppWhitelisted(packageName: String, isWhitelisted: Boolean) {
        val currentWhitelisted = getWhitelistedApps().toMutableSet()
        if (isWhitelisted) {
            currentWhitelisted.add(packageName)
        } else {
            currentWhitelisted.remove(packageName)
        }
        sharedPreferences.edit { putStringSet(KEY_WHITELIST, currentWhitelisted) }
    }
    
    fun isAppWhitelisted(packageName: String): Boolean {
        return getWhitelistedApps().contains(packageName)
    }
    
    // General settings
    fun isAutoUpdateEnabled(): Boolean {
        return sharedPreferences.getBoolean(KEY_AUTO_UPDATE, true)
    }
    
    fun setAutoUpdateEnabled(enabled: Boolean) {
        sharedPreferences.edit { putBoolean(KEY_AUTO_UPDATE, enabled) }
    }
    
    fun isDebugMode(): Boolean {
        return sharedPreferences.getBoolean(KEY_DEBUG_MODE, false)
    }
    
    fun setDebugMode(enabled: Boolean) {
        sharedPreferences.edit { putBoolean(KEY_DEBUG_MODE, enabled) }
    }
    
    fun isMLDetectionEnabled(): Boolean {
        return sharedPreferences.getBoolean(KEY_ML_DETECTION, true)
    }
    
    fun setMLDetectionEnabled(enabled: Boolean) {
        sharedPreferences.edit { putBoolean(KEY_ML_DETECTION, enabled) }
    }
    
    // Ad type blocking preferences
    fun isInterstitialBlockingEnabled(): Boolean {
        return sharedPreferences.getBoolean(KEY_BLOCK_INTERSTITIALS, true)
    }
    
    fun setInterstitialBlockingEnabled(enabled: Boolean) {
        sharedPreferences.edit { putBoolean(KEY_BLOCK_INTERSTITIALS, enabled) }
    }
    
    fun isBannerBlockingEnabled(): Boolean {
        return sharedPreferences.getBoolean(KEY_BLOCK_BANNERS, true)
    }
    
    fun setBannerBlockingEnabled(enabled: Boolean) {
        sharedPreferences.edit { putBoolean(KEY_BLOCK_BANNERS, enabled) }
    }
    
    fun isNativeBlockingEnabled(): Boolean {
        return sharedPreferences.getBoolean(KEY_BLOCK_NATIVE, true)
    }
    
    fun setNativeBlockingEnabled(enabled: Boolean) {
        sharedPreferences.edit { putBoolean(KEY_BLOCK_NATIVE, enabled) }
    }
    
    fun isVideoBlockingEnabled(): Boolean {
        return sharedPreferences.getBoolean(KEY_BLOCK_VIDEO, true)
    }
    
    fun setVideoBlockingEnabled(enabled: Boolean) {
        sharedPreferences.edit { putBoolean(KEY_BLOCK_VIDEO, enabled) }
    }
    
    // Statistics
    fun getTotalAdsBlocked(): Long {
        return sharedPreferences.getLong(KEY_TOTAL_ADS_BLOCKED, 0L)
    }
    
    fun incrementAdsBlocked(count: Long = 1L) {
        val current = getTotalAdsBlocked()
        sharedPreferences.edit { putLong(KEY_TOTAL_ADS_BLOCKED, current + count) }
    }
    
    fun resetStatistics() {
        sharedPreferences.edit {
            remove(KEY_TOTAL_ADS_BLOCKED)
        }
    }
    
    // First run
    fun isFirstRun(): Boolean {
        return sharedPreferences.getBoolean(KEY_FIRST_RUN, true)
    }
    
    fun setFirstRunCompleted() {
        sharedPreferences.edit { putBoolean(KEY_FIRST_RUN, false) }
    }
    
    // Notifications
    fun areNotificationsEnabled(): Boolean {
        return sharedPreferences.getBoolean(KEY_NOTIFICATIONS_ENABLED, true)
    }
    
    fun setNotificationsEnabled(enabled: Boolean) {
        sharedPreferences.edit { putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled) }
    }
    
    // Log level
    fun getLogLevel(): String {
        return sharedPreferences.getString(KEY_LOG_LEVEL, "INFO") ?: "INFO"
    }
    
    fun setLogLevel(level: String) {
        sharedPreferences.edit { putString(KEY_LOG_LEVEL, level) }
    }
    
    // Export/Import preferences
    fun exportSettings(): Map<String, Any> {
        return mapOf(
            "blocked_apps" to getBlockedApps(),
            "whitelisted_apps" to getWhitelistedApps(),
            "auto_update" to isAutoUpdateEnabled(),
            "debug_mode" to isDebugMode(),
            "ml_detection" to isMLDetectionEnabled(),
            "block_interstitials" to isInterstitialBlockingEnabled(),
            "block_banners" to isBannerBlockingEnabled(),
            "block_native" to isNativeBlockingEnabled(),
            "block_video" to isVideoBlockingEnabled(),
            "notifications_enabled" to areNotificationsEnabled(),
            "log_level" to getLogLevel()
        )
    }
    
    fun importSettings(settings: Map<String, Any>) {
        sharedPreferences.edit {
            settings["blocked_apps"]?.let { putStringSet(KEY_BLOCKED_APPS, it as Set<String>) }
            settings["whitelisted_apps"]?.let { putStringSet(KEY_WHITELIST, it as Set<String>) }
            settings["auto_update"]?.let { putBoolean(KEY_AUTO_UPDATE, it as Boolean) }
            settings["debug_mode"]?.let { putBoolean(KEY_DEBUG_MODE, it as Boolean) }
            settings["ml_detection"]?.let { putBoolean(KEY_ML_DETECTION, it as Boolean) }
            settings["block_interstitials"]?.let { putBoolean(KEY_BLOCK_INTERSTITIALS, it as Boolean) }
            settings["block_banners"]?.let { putBoolean(KEY_BLOCK_BANNERS, it as Boolean) }
            settings["block_native"]?.let { putBoolean(KEY_BLOCK_NATIVE, it as Boolean) }
            settings["block_video"]?.let { putBoolean(KEY_BLOCK_VIDEO, it as Boolean) }
            settings["notifications_enabled"]?.let { putBoolean(KEY_NOTIFICATIONS_ENABLED, it as Boolean) }
            settings["log_level"]?.let { putString(KEY_LOG_LEVEL, it as String) }
        }
    }
}
