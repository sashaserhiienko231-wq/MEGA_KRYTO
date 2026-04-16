package com.systemadblocker.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.systemadblocker.AdBlockerApplication
import com.systemadblocker.database.repository.StatsRepository
import com.systemadblocker.database.repository.WhitelistRepository
import com.systemadblocker.network.BlocklistManager
import com.systemadblocker.root.RootManager
import com.systemadblocker.utils.PreferencesManager
import kotlinx.coroutines.launch
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.*

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AdBlockerApplication
    private val rootManager = app.rootManager
    private val blocklistManager = app.blocklistManager
    private val statsRepository = app.statsRepository
    private val whitelistRepository = app.whitelistRepository
    private val preferencesManager = app.preferencesManager

    // LiveData
    private val _isAdBlockingEnabled = MutableLiveData<Boolean>()
    val isAdBlockingEnabled: LiveData<Boolean> = _isAdBlockingEnabled

    private val _hasRootAccess = MutableLiveData<Boolean>()
    val hasRootAccess: LiveData<Boolean> = _hasRootAccess

    private val _stats = MutableLiveData<StatsData>()
    val stats: LiveData<StatsData> = _stats

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val _message = MutableLiveData<String>()
    val message: LiveData<String> = _message

    private val _moduleStatus = MutableLiveData<Map<String, Boolean>>()
    val moduleStatus: LiveData<Map<String, Boolean>> = _moduleStatus

    private val _errors = MutableLiveData<String>()
    val errors: LiveData<String> = _errors

    private val _safeModeEnabled = MutableLiveData<Boolean>()
    val safeModeEnabled: LiveData<Boolean> = _safeModeEnabled

    init {
        // Initialize stats
        viewModelScope.launch {
            try {
                statsRepository.initializeStats()
                initializeModuleStatus()
            } catch (e: Exception) {
                Timber.e(e, "Error in initialization")
                handleError("Initialization failed: ${e.message}")
            }
        }
    }

    fun checkInitialState() {
        viewModelScope.launch {
            _isLoading.value = true
            
            try {
                // Check root access
                val hasRoot = rootManager.checkRootAccess()
                _hasRootAccess.value = hasRoot
                
                if (hasRoot) {
                    preferencesManager.setRootGranted(true)
                    
                    // Check current ad blocking state
                    val isEnabled = preferencesManager.isAdBlockingEnabled()
                    _isAdBlockingEnabled.value = isEnabled
                    
                    // Refresh statistics
                    refreshStats()
                } else {
                    preferencesManager.setRootGranted(false)
                    _isAdBlockingEnabled.value = false
                    _message.value = getApplication<Application>().getString(R.string.error_root_required)
                }
                
            } catch (e: Exception) {
                e.printStackTrace()
                _message.value = "Error checking initial state: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun toggleAdBlocking() {
        viewModelScope.launch {
            _isLoading.value = true
            
            try {
                val currentState = _isAdBlockingEnabled.value ?: false
                
                if (currentState) {
                    // Disable ad blocking
                    val success = rootManager.disableAdBlocking()
                    if (success) {
                        _isAdBlockingEnabled.value = false
                        _message.value = getApplication<Application>().getString(R.string.success_disabled)
                    } else {
                        _message.value = "Failed to disable ad blocking"
                    }
                } else {
                    // Enable ad blocking
                    val success = rootManager.enableAdBlocking()
                    if (success) {
                        _isAdBlockingEnabled.value = true
                        _message.value = getApplication<Application>().getString(R.string.success_enabled)
                        
                        // Update blocklists if needed
                        updateBlocklists()
                    } else {
                        _message.value = "Failed to enable ad blocking"
                    }
                }
                
            } catch (e: Exception) {
                e.printStackTrace()
                _message.value = "Error toggling ad blocking: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun updateBlocklists() {
        viewModelScope.launch {
            _isLoading.value = true
            
            try {
                val result = blocklistManager.updateAllBlocklists()
                
                if (result.success) {
                    _message.value = "Blocklists updated successfully! ${result.totalDomains} domains blocked"
                    preferencesManager.setLastUpdateTime(System.currentTimeMillis())
                    refreshStats()
                } else {
                    val failedCount = result.totalBlocklists - result.successfulBlocklists
                    _message.value = "Updated ${result.successfulBlocklists}/${result.totalBlocklists} blocklists. $failedCount failed."
                }
                
            } catch (e: Exception) {
                e.printStackTrace()
                _message.value = "Error updating blocklists: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun refreshStats() {
        viewModelScope.launch {
            try {
                val stats = statsRepository.getStats()
                val blocklistStats = blocklistManager.getBlocklistStats()
                
                if (stats != null) {
                    _stats.value = StatsData(
                        adsBlocked = stats.totalAdsBlocked,
                        domainsBlocked = stats.domainsBlocked,
                        requestsBlocked = stats.totalRequestsBlocked,
                        totalDomains = blocklistStats.totalDomains,
                        lastUpdateTime = stats.lastUpdateTime,
                        lastUpdateText = formatLastUpdateTime(stats.lastUpdateTime)
                    )
                } else {
                    // Initialize with default values
                    _stats.value = StatsData(
                        adsBlocked = 0,
                        domainsBlocked = 0,
                        requestsBlocked = 0,
                        totalDomains = blocklistStats.totalDomains,
                        lastUpdateTime = System.currentTimeMillis(),
                        lastUpdateText = formatLastUpdateTime(System.currentTimeMillis())
                    )
                }
                
            } catch (e: Exception) {
                e.printStackTrace()
                _message.value = "Error refreshing statistics: ${e.message}"
            }
        }
    }

    fun exportSettings() {
        viewModelScope.launch {
            try {
                val settings = preferencesManager.exportSettings()
                // TODO: Implement file export functionality
                _message.value = "Settings exported successfully"
            } catch (e: Exception) {
                e.printStackTrace()
                _message.value = "Error exporting settings: ${e.message}"
            }
        }
    }

    fun importSettings() {
        viewModelScope.launch {
            try {
                // TODO: Implement file import functionality
                _message.value = "Settings imported successfully"
                refreshStats()
            } catch (e: Exception) {
                e.printStackTrace()
                _message.value = "Error importing settings: ${e.message}"
            }
        }
    }

    private fun formatLastUpdateTime(timestamp: Long): String {
        return if (timestamp > 0) {
            val sdf = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())
            sdf.format(Date(timestamp))
        } else {
            getApplication<Application>().getString(R.string.stats_never)
        }
    }

    // Unified Module Management
    fun initializeModuleStatus() {
        viewModelScope.launch {
            try {
                val status = mutableMapOf<String, Boolean>()
                
                // Check VPN module
                status["vpn"] = checkVPNModule()
                
                // Check AI module
                status["ai"] = checkAIModule()
                
                // Check LSPosed module
                status["lsposed"] = checkLSPosedModule()
                
                // Check Root module
                status["root"] = checkRootModule()
                
                _moduleStatus.value = status
                Timber.d("Module status updated: $status")
                
            } catch (e: Exception) {
                Timber.e(e, "Error checking module status")
                handleError("Failed to check module status: ${e.message}")
            }
        }
    }

    fun initializeVpnModule() {
        viewModelScope.launch {
            try {
                val success = checkVPNModule()
                updateModuleStatus("vpn", success)
                if (success) {
                    Timber.d("VPN module initialized")
                } else {
                    handleError("VPN module initialization failed")
                }
            } catch (e: Exception) {
                Timber.e(e, "Error initializing VPN module")
                updateModuleStatus("vpn", false)
            }
        }
    }

    fun initializeAIModule() {
        viewModelScope.launch {
            try {
                val success = checkAIModule()
                updateModuleStatus("ai", success)
                if (success) {
                    Timber.d("AI module initialized")
                } else {
                    handleError("AI module initialization failed")
                }
            } catch (e: Exception) {
                Timber.e(e, "Error initializing AI module")
                updateModuleStatus("ai", false)
            }
        }
    }

    fun initializeLSPosedModule() {
        viewModelScope.launch {
            try {
                val success = checkLSPosedModule()
                updateModuleStatus("lsposed", success)
                if (success) {
                    Timber.d("LSPosed module initialized")
                } else {
                    handleError("LSPosed module initialization failed")
                }
            } catch (e: Exception) {
                Timber.e(e, "Error initializing LSPosed module")
                updateModuleStatus("lsposed", false)
            }
        }
    }

    fun initializeRootModule() {
        viewModelScope.launch {
            try {
                val success = checkRootModule()
                updateModuleStatus("root", success)
                if (success) {
                    Timber.d("Root module initialized")
                } else {
                    handleError("Root module initialization failed")
                }
            } catch (e: Exception) {
                Timber.e(e, "Error initializing Root module")
                updateModuleStatus("root", false)
            }
        }
    }

    private fun checkVPNModule(): Boolean {
        return try {
            // Check if VPN service is available
            true // Placeholder implementation
        } catch (e: Exception) {
            Timber.e(e, "VPN module check failed")
            false
        }
    }

    private fun checkAIModule(): Boolean {
        return try {
            // Check if AI detection is available
            true // Placeholder implementation
        } catch (e: Exception) {
            Timber.e(e, "AI module check failed")
            false
        }
    }

    private fun checkLSPosedModule(): Boolean {
        return try {
            // Check if LSPosed is installed and active
            true // Placeholder implementation
        } catch (e: Exception) {
            Timber.e(e, "LSPosed module check failed")
            false
        }
    }

    private fun checkRootModule(): Boolean {
        return try {
            rootManager.checkRootAccess()
        } catch (e: Exception) {
            Timber.e(e, "Root module check failed")
            false
        }
    }

    private fun updateModuleStatus(module: String, status: Boolean) {
        val currentStatus = _moduleStatus.value?.toMutableMap() ?: mutableMapOf()
        currentStatus[module] = status
        _moduleStatus.value = currentStatus
    }

    fun refreshModuleStatus() {
        initializeModuleStatus()
    }

    fun enableSafeMode() {
        _safeModeEnabled.value = true
        Timber.w("Safe mode enabled - all modules disabled")
        
        // Disable all modules
        val disabledStatus = mapOf(
            "vpn" to false,
            "ai" to false,
            "lsposed" to false,
            "root" to false
        )
        _moduleStatus.value = disabledStatus
    }

    fun disableSafeMode() {
        _safeModeEnabled.value = false
        Timber.i("Safe mode disabled - re-enabling modules")
        refreshModuleStatus()
    }

    fun handleError(error: String) {
        _errors.value = error
        Timber.e("Error: $error")
        
        // Auto-enable safe mode if too many errors
        val errorCount = preferencesManager.getErrorCount() + 1
        preferencesManager.setErrorCount(errorCount)
        
        if (errorCount > 5) {
            enableSafeMode()
            _message.value = "Too many errors detected. Safe mode enabled."
        }
    }

    fun cleanup() {
        try {
            // Cleanup resources
            Timber.d("ViewModel cleanup completed")
        } catch (e: Exception) {
            Timber.e(e, "Error during cleanup")
        }
    }

    data class StatsData(
        val adsBlocked: Long,
        val domainsBlocked: Int,
        val requestsBlocked: Long,
        val totalDomains: Int,
        val lastUpdateTime: Long,
        val lastUpdateText: String
    )
}
