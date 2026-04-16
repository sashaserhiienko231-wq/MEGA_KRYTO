package com.systemadblocker.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

class PreferencesManager(context: Context) {

    companion object {
        private const val PREFS_NAME = "adblocker_preferences"
        
        // Main settings
        private const val KEY_AD_BLOCKING_ENABLED = "ad_blocking_enabled"
        private const val KEY_FIRST_RUN = "first_run"
        private const val KEY_ROOT_GRANTED = "root_granted"
        
        // Blocklist settings
        private const val KEY_LAST_UPDATE_TIME = "last_update_time"
        private const val KEY_UPDATE_FREQUENCY = "update_frequency"
        private const val KEY_AUTO_UPDATE_ENABLED = "auto_update_enabled"
        
        // Blocklist sources
        private const val KEY_OISD_ENABLED = "oisd_enabled"
        private const val KEY_STEVENBLACK_ENABLED = "stevenblack_enabled"
        private const val KEY_ADAWAY_ENABLED = "adaway_enabled"
        private const val KEY_CUSTOM_ENABLED = "custom_enabled"
        private const val KEY_CUSTOM_URL = "custom_url"
        
        // DNS settings
        private const val KEY_DNS_OVERRIDE_ENABLED = "dns_override_enabled"
        private const val KEY_DNS_SERVER = "dns_server"
        private const val KEY_CUSTOM_DNS = "custom_dns"
        
        // Firewall settings
        private const val KEY_FIREWALL_ENABLED = "firewall_enabled"
        
        // YouTube settings
        private const val KEY_YOUTUBE_ADS_ENABLED = "youtube_ads_enabled"
        private const val KEY_YOUTUBE_SUGGESTIONS_ENABLED = "youtube_suggestions_enabled"
        private const val KEY_YOUTUBE_COMMENTS_ENABLED = "youtube_comments_enabled"
        
        // Statistics
        private const val KEY_TOTAL_ADS_BLOCKED = "total_ads_blocked"
        private const val KEY_TOTAL_REQUESTS_BLOCKED = "total_requests_blocked"
        private const val KEY_START_TIME = "start_time"
        
        // Error tracking
        private const val KEY_ERROR_COUNT = "error_count"
        private const val KEY_LAST_ERROR_TIME = "last_error_time"
        private const val KEY_SAFE_MODE_ENABLED = "safe_mode_enabled"
        
        // Update frequency values
        const val UPDATE_DAILY = "daily"
        const val UPDATE_WEEKLY = "weekly"
        const val UPDATE_MONTHLY = "monthly"
        const val UPDATE_MANUAL = "manual"
        
        // DNS server values
        const val DNS_SYSTEM = "system"
        const val DNS_ADGUARD = "adguard"
        const val DNS_CLOUDFLARE_FAMILY = "cloudflare_family"
        const val DNS_CUSTOM = "custom"
    }

    private val sharedPreferences: SharedPreferences = 
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Main settings
    fun isAdBlockingEnabled(): Boolean = sharedPreferences.getBoolean(KEY_AD_BLOCKING_ENABLED, false)
    fun setAdBlockingEnabled(enabled: Boolean) = sharedPreferences.edit { putBoolean(KEY_AD_BLOCKING_ENABLED, enabled) }
    
    fun isFirstRun(): Boolean = sharedPreferences.getBoolean(KEY_FIRST_RUN, true)
    fun setFirstRun(firstRun: Boolean) = sharedPreferences.edit { putBoolean(KEY_FIRST_RUN, firstRun) }
    
    fun isRootGranted(): Boolean = sharedPreferences.getBoolean(KEY_ROOT_GRANTED, false)
    fun setRootGranted(granted: Boolean) = sharedPreferences.edit { putBoolean(KEY_ROOT_GRANTED, granted) }

    // Blocklist settings
    fun getLastUpdateTime(): Long = sharedPreferences.getLong(KEY_LAST_UPDATE_TIME, 0)
    fun setLastUpdateTime(time: Long) = sharedPreferences.edit { putLong(KEY_LAST_UPDATE_TIME, time) }
    
    fun getUpdateFrequency(): String = sharedPreferences.getString(KEY_UPDATE_FREQUENCY, UPDATE_WEEKLY) ?: UPDATE_WEEKLY
    fun setUpdateFrequency(frequency: String) = sharedPreferences.edit { putString(KEY_UPDATE_FREQUENCY, frequency) }
    
    fun isAutoUpdateEnabled(): Boolean = sharedPreferences.getBoolean(KEY_AUTO_UPDATE_ENABLED, true)
    fun setAutoUpdateEnabled(enabled: Boolean) = sharedPreferences.edit { putBoolean(KEY_AUTO_UPDATE_ENABLED, enabled) }

    // Blocklist sources
    fun isOisdEnabled(): Boolean = sharedPreferences.getBoolean(KEY_OISD_ENABLED, true)
    fun setOisdEnabled(enabled: Boolean) = sharedPreferences.edit { putBoolean(KEY_OISD_ENABLED, enabled) }
    
    fun isStevenBlackEnabled(): Boolean = sharedPreferences.getBoolean(KEY_STEVENBLACK_ENABLED, true)
    fun setStevenBlackEnabled(enabled: Boolean) = sharedPreferences.edit { putBoolean(KEY_STEVENBLACK_ENABLED, enabled) }
    
    fun isAdAwayEnabled(): Boolean = sharedPreferences.getBoolean(KEY_ADAWAY_ENABLED, true)
    fun setAdAwayEnabled(enabled: Boolean) = sharedPreferences.edit { putBoolean(KEY_ADAWAY_ENABLED, enabled) }
    
    fun isCustomEnabled(): Boolean = sharedPreferences.getBoolean(KEY_CUSTOM_ENABLED, false)
    fun setCustomEnabled(enabled: Boolean) = sharedPreferences.edit { putBoolean(KEY_CUSTOM_ENABLED, enabled) }
    
    fun getCustomUrl(): String = sharedPreferences.getString(KEY_CUSTOM_URL, "") ?: ""
    fun setCustomUrl(url: String) = sharedPreferences.edit { putString(KEY_CUSTOM_URL, url) }

    // DNS settings
    fun isDnsOverrideEnabled(): Boolean = sharedPreferences.getBoolean(KEY_DNS_OVERRIDE_ENABLED, false)
    fun setDnsOverrideEnabled(enabled: Boolean) = sharedPreferences.edit { putBoolean(KEY_DNS_OVERRIDE_ENABLED, enabled) }
    
    fun getDnsServer(): String = sharedPreferences.getString(KEY_DNS_SERVER, DNS_SYSTEM) ?: DNS_SYSTEM
    fun setDnsServer(server: String) = sharedPreferences.edit { putString(KEY_DNS_SERVER, server) }
    
    fun getCustomDns(): String = sharedPreferences.getString(KEY_CUSTOM_DNS, "") ?: ""
    fun setCustomDns(dns: String) = sharedPreferences.edit { putString(KEY_CUSTOM_DNS, dns) }

    // Firewall settings
    fun isFirewallEnabled(): Boolean = sharedPreferences.getBoolean(KEY_FIREWALL_ENABLED, false)
    fun setFirewallEnabled(enabled: Boolean) = sharedPreferences.edit { putBoolean(KEY_FIREWALL_ENABLED, enabled) }

    // YouTube settings
    fun isYouTubeAdsEnabled(): Boolean = sharedPreferences.getBoolean(KEY_YOUTUBE_ADS_ENABLED, true)
    fun setYouTubeAdsEnabled(enabled: Boolean) = sharedPreferences.edit { putBoolean(KEY_YOUTUBE_ADS_ENABLED, enabled) }
    
    fun isYouTubeSuggestionsEnabled(): Boolean = sharedPreferences.getBoolean(KEY_YOUTUBE_SUGGESTIONS_ENABLED, false)
    fun setYouTubeSuggestionsEnabled(enabled: Boolean) = sharedPreferences.edit { putBoolean(KEY_YOUTUBE_SUGGESTIONS_ENABLED, enabled) }
    
    fun isYouTubeCommentsEnabled(): Boolean = sharedPreferences.getBoolean(KEY_YOUTUBE_COMMENTS_ENABLED, false)
    fun setYouTubeCommentsEnabled(enabled: Boolean) = sharedPreferences.edit { putBoolean(KEY_YOUTUBE_COMMENTS_ENABLED, enabled) }

    // Statistics
    fun getTotalAdsBlocked(): Long = sharedPreferences.getLong(KEY_TOTAL_ADS_BLOCKED, 0)
    fun setTotalAdsBlocked(count: Long) = sharedPreferences.edit { putLong(KEY_TOTAL_ADS_BLOCKED, count) }
    fun incrementAdsBlocked() = sharedPreferences.edit { putLong(KEY_TOTAL_ADS_BLOCKED, getTotalAdsBlocked() + 1) }
    
    fun getTotalRequestsBlocked(): Long = sharedPreferences.getLong(KEY_TOTAL_REQUESTS_BLOCKED, 0)
    fun setTotalRequestsBlocked(count: Long) = sharedPreferences.edit { putLong(KEY_TOTAL_REQUESTS_BLOCKED, count) }
    fun incrementRequestsBlocked() = sharedPreferences.edit { putLong(KEY_TOTAL_REQUESTS_BLOCKED, getTotalRequestsBlocked() + 1) }
    
    fun getStartTime(): Long = sharedPreferences.getLong(KEY_START_TIME, System.currentTimeMillis())
    fun setStartTime(time: Long) = sharedPreferences.edit { putLong(KEY_START_TIME, time) }

    // Utility methods
    fun getEnabledBlocklistSources(): Map<String, Boolean> {
        return mapOf(
            "oisd" to isOisdEnabled(),
            "stevenblack" to isStevenBlackEnabled(),
            "adaway" to isAdAwayEnabled(),
            "custom" to isCustomEnabled()
        )
    }

    fun setBlocklistSourceEnabled(source: String, enabled: Boolean) {
        when (source) {
            "oisd" -> setOisdEnabled(enabled)
            "stevenblack" -> setStevenBlackEnabled(enabled)
            "adaway" -> setAdAwayEnabled(enabled)
            "custom" -> setCustomEnabled(enabled)
        }
    }

    fun getDnsServers(): List<String> {
        val server = getDnsServer()
        return when (server) {
            DNS_ADGUARD -> listOf("94.140.14.14", "94.140.15.15")
            DNS_CLOUDFLARE_FAMILY -> listOf("1.1.1.3", "1.0.0.3")
            DNS_CUSTOM -> {
                val customDns = getCustomDns()
                if (customDns.isNotBlank()) listOf(customDns) else emptyList()
            }
            else -> emptyList()
        }
    }

    fun resetStatistics() {
        sharedPreferences.edit {
            putLong(KEY_TOTAL_ADS_BLOCKED, 0)
            putLong(KEY_TOTAL_REQUESTS_BLOCKED, 0)
            putLong(KEY_START_TIME, System.currentTimeMillis())
        }
    }

    fun exportSettings(): Map<String, Any?> {
        return mapOf(
            KEY_AD_BLOCKING_ENABLED to isAdBlockingEnabled(),
            KEY_UPDATE_FREQUENCY to getUpdateFrequency(),
            KEY_AUTO_UPDATE_ENABLED to isAutoUpdateEnabled(),
            KEY_OISD_ENABLED to isOisdEnabled(),
            KEY_STEVENBLACK_ENABLED to isStevenBlackEnabled(),
            KEY_ADAWAY_ENABLED to isAdAwayEnabled(),
            KEY_CUSTOM_ENABLED to isCustomEnabled(),
            KEY_CUSTOM_URL to getCustomUrl(),
            KEY_DNS_OVERRIDE_ENABLED to isDnsOverrideEnabled(),
            KEY_DNS_SERVER to getDnsServer(),
            KEY_CUSTOM_DNS to getCustomDns(),
            KEY_FIREWALL_ENABLED to isFirewallEnabled(),
            KEY_YOUTUBE_ADS_ENABLED to isYouTubeAdsEnabled(),
            KEY_YOUTUBE_SUGGESTIONS_ENABLED to isYouTubeSuggestionsEnabled(),
            KEY_YOUTUBE_COMMENTS_ENABLED to isYouTubeCommentsEnabled()
        )
    }

    fun importSettings(settings: Map<String, Any?>) {
        sharedPreferences.edit {
            settings.forEach { (key, value) ->
                when (value) {
                    is Boolean -> putBoolean(key, value)
                    is String -> putString(key, value)
                    is Long -> putLong(key, value)
                    is Int -> putInt(key, value)
                }
            }
        }
    }

    // Error tracking
    fun getErrorCount(): Int = sharedPreferences.getInt(KEY_ERROR_COUNT, 0)
    fun setErrorCount(count: Int) = sharedPreferences.edit { putInt(KEY_ERROR_COUNT, count) }
    fun incrementErrorCount() = sharedPreferences.edit { putInt(KEY_ERROR_COUNT, getErrorCount() + 1) }
    
    fun getLastErrorTime(): Long = sharedPreferences.getLong(KEY_LAST_ERROR_TIME, 0)
    fun setLastErrorTime(time: Long) = sharedPreferences.edit { putLong(KEY_LAST_ERROR_TIME, time) }
    
    fun isSafeModeEnabled(): Boolean = sharedPreferences.getBoolean(KEY_SAFE_MODE_ENABLED, false)
    fun setSafeModeEnabled(enabled: Boolean) = sharedPreferences.edit { putBoolean(KEY_SAFE_MODE_ENABLED, enabled) }

    fun clearAllPreferences() {
        sharedPreferences.edit().clear().apply()
    }
}
