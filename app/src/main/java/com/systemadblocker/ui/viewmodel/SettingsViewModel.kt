package com.systemadblocker.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.systemadblocker.AdBlockerApplication
import com.systemadblocker.network.BlocklistManager
import com.systemadblocker.root.RootManager
import com.systemadblocker.utils.PreferencesManager
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AdBlockerApplication
    private val rootManager = app.rootManager
    private val blocklistManager = app.blocklistManager
    private val preferencesManager = app.preferencesManager

    private val _message = MutableLiveData<String>()
    val message: LiveData<String> = _message

    fun toggleBlocklist(source: String, enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesManager.setBlocklistSourceEnabled(source, enabled)
                _message.value = "Blocklist '$source' ${if (enabled) "enabled" else "disabled"}"
                
                // Update blocklists if ad blocking is enabled
                if (preferencesManager.isAdBlockingEnabled()) {
                    blocklistManager.updateAllBlocklists()
                }
                
            } catch (e: Exception) {
                e.printStackTrace()
                _message.value = "Error toggling blocklist: ${e.message}"
            }
        }
    }

    fun toggleDnsOverride(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesManager.setDnsOverrideEnabled(enabled)
                
                if (enabled) {
                    val dnsServers = preferencesManager.getDnsServers()
                    val success = rootManager.setDnsOverride(dnsServers)
                    _message.value = if (success) {
                        "DNS override enabled"
                    } else {
                        "Failed to enable DNS override"
                    }
                } else {
                    val success = rootManager.setDnsOverride(emptyList())
                    _message.value = if (success) {
                        "DNS override disabled"
                    } else {
                        "Failed to disable DNS override"
                    }
                }
                
            } catch (e: Exception) {
                e.printStackTrace()
                _message.value = "Error toggling DNS override: ${e.message}"
            }
        }
    }

    fun setDnsServer(server: String) {
        viewModelScope.launch {
            try {
                preferencesManager.setDnsServer(server)
                
                if (preferencesManager.isDnsOverrideEnabled()) {
                    val dnsServers = preferencesManager.getDnsServers()
                    val success = rootManager.setDnsOverride(dnsServers)
                    _message.value = if (success) {
                        "DNS server changed to $server"
                    } else {
                        "Failed to change DNS server"
                    }
                } else {
                    _message.value = "DNS server set to $server (enable DNS override to apply)"
                }
                
            } catch (e: Exception) {
                e.printStackTrace()
                _message.value = "Error setting DNS server: ${e.message}"
            }
        }
    }

    fun toggleYouTubeAds(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesManager.setYouTubeAdsEnabled(enabled)
                _message.value = "YouTube ads ${if (enabled) "blocked" else "unblocked"}"
                
                // Update blocklists if ad blocking is enabled
                if (preferencesManager.isAdBlockingEnabled()) {
                    blocklistManager.updateAllBlocklists()
                }
                
            } catch (e: Exception) {
                e.printStackTrace()
                _message.value = "Error toggling YouTube ads: ${e.message}"
            }
        }
    }

    fun toggleYouTubeSuggestions(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesManager.setYouTubeSuggestionsEnabled(enabled)
                _message.value = "YouTube suggestions ${if (enabled) "blocked" else "unblocked"}"
                
            } catch (e: Exception) {
                e.printStackTrace()
                _message.value = "Error toggling YouTube suggestions: ${e.message}"
            }
        }
    }

    fun toggleYouTubeComments(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesManager.setYouTubeCommentsEnabled(enabled)
                _message.value = "YouTube comments ${if (enabled) "blocked" else "unblocked"}"
                
            } catch (e: Exception) {
                e.printStackTrace()
                _message.value = "Error toggling YouTube comments: ${e.message}"
            }
        }
    }

    fun setUpdateFrequency(frequency: String) {
        viewModelScope.launch {
            try {
                preferencesManager.setUpdateFrequency(frequency)
                _message.value = "Update frequency set to $frequency"
                
            } catch (e: Exception) {
                e.printStackTrace()
                _message.value = "Error setting update frequency: ${e.message}"
            }
        }
    }

    fun updateBlocklists() {
        viewModelScope.launch {
            try {
                val result = blocklistManager.updateAllBlocklists()
                
                if (result.success) {
                    _message.value = "Blocklists updated successfully! ${result.totalDomains} domains blocked"
                    preferencesManager.setLastUpdateTime(System.currentTimeMillis())
                } else {
                    val failedCount = result.totalBlocklists - result.successfulBlocklists
                    _message.value = "Updated ${result.successfulBlocklists}/${result.totalBlocklists} blocklists. $failedCount failed."
                }
                
            } catch (e: Exception) {
                e.printStackTrace()
                _message.value = "Error updating blocklists: ${e.message}"
            }
        }
    }

    fun toggleFirewall(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesManager.setFirewallEnabled(enabled)
                _message.value = "App firewall ${if (enabled) "enabled" else "disabled"}"
                
            } catch (e: Exception) {
                e.printStackTrace()
                _message.value = "Error toggling firewall: ${e.message}"
            }
        }
    }
}
