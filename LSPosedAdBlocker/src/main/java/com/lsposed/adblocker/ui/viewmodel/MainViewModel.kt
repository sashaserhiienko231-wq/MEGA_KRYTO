package com.lsposed.adblocker.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.lifecycle.*
import com.lsposed.adblocker.MainHook
import com.lsposed.adblocker.data.AppInfo
import com.lsposed.adblocker.data.PreferencesManager
import com.lsposed.adblocker.utils.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class MainViewModel(application: Application) : AndroidViewModel(application) {
    
    private val context = application.applicationContext
    private val preferencesManager = PreferencesManager(context)
    
    private val _installedApps = MutableLiveData<List<AppInfo>>()
    val installedApps: LiveData<List<AppInfo>> = _installedApps
    
    private val _filteredApps = MutableLiveData<List<AppInfo>>()
    val filteredApps: LiveData<List<AppInfo>> = _filteredApps
    
    private val _blockedAppsCount = MutableLiveData<Int>()
    val blockedAppsCount: LiveData<Int> = _blockedAppsCount
    
    private val _totalAdsBlocked = MutableLiveData<Long>()
    val totalAdsBlocked: LiveData<Long> = _totalAdsBlocked
    
    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading
    
    private var allApps: List<AppInfo> = emptyList()
    
    init {
        // Observe filtered apps and update installed apps
        _filteredApps.observeForever { apps ->
            _installedApps.value = apps
        }
        
        refreshStats()
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            _isLoading.value = true
            
            try {
                val apps = withContext(Dispatchers.IO) {
                    getInstalledApps()
                }
                
                allApps = apps
                _filteredApps.value = apps
                updateBlockedAppsCount()
                
            } catch (e: Exception) {
                Timber.e(e, "Failed to load installed apps")
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun getInstalledApps(): List<AppInfo> {
        val packageManager = context.packageManager
        val installedPackages = packageManager.getInstalledPackages(PackageManager.GET_META_DATA)
        val blockedPackages = preferencesManager.getBlockedApps()
        
        return installedPackages
            .filter { packageInfo ->
                // Filter system apps and our own app
                val isSystemApp = (packageInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val isOurApp = packageInfo.packageName == context.packageName
                !isSystemApp && !isOurApp
            }
            .map { packageInfo ->
                val appInfo = packageInfo.applicationInfo
                val label = packageManager.getApplicationLabel(appInfo).toString()
                val isBlocked = blockedPackages.contains(packageInfo.packageName)
                
                AppInfo(
                    packageName = packageInfo.packageName,
                    label = label,
                    icon = appInfo.loadIcon(packageManager),
                    isBlocked = isBlocked,
                    versionName = packageInfo.versionName ?: "",
                    versionCode = packageInfo.longVersionCode,
                    installTime = packageInfo.firstInstallTime,
                    updateTime = packageInfo.lastUpdateTime
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    fun toggleAppBlocking(appInfo: AppInfo) {
        viewModelScope.launch {
            try {
                val newBlockedState = !appInfo.isBlocked
                preferencesManager.setAppBlocked(appInfo.packageName, newBlockedState)
                
                // Update the app info
                val updatedApps = allApps.map { app ->
                    if (app.packageName == appInfo.packageName) {
                        app.copy(isBlocked = newBlockedState)
                    } else {
                        app
                    }
                }
                
                allApps = updatedApps
                _filteredApps.value = updatedApps.filter { currentFilter() }
                updateBlockedAppsCount()
                
                Timber.d("Toggled blocking for ${appInfo.packageName}: $newBlockedState")
                
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle app blocking")
            }
        }
    }

    fun filterApps(query: String) {
        currentFilter = { app ->
            query.isEmpty() || 
            app.label.contains(query, ignoreCase = true) ||
            app.packageName.contains(query, ignoreCase = true)
        }
        _filteredApps.value = allApps.filter(currentFilter)
    }

    fun refreshApps() {
        loadInstalledApps()
    }

    fun enableAllApps() {
        viewModelScope.launch {
            try {
                allApps.forEach { app ->
                    preferencesManager.setAppBlocked(app.packageName, true)
                }
                
                val updatedApps = allApps.map { it.copy(isBlocked = true) }
                allApps = updatedApps
                _filteredApps.value = updatedApps.filter(currentFilter)
                updateBlockedAppsCount()
                
            } catch (e: Exception) {
                Timber.e(e, "Failed to enable all apps")
            }
        }
    }

    fun disableAllApps() {
        viewModelScope.launch {
            try {
                allApps.forEach { app ->
                    preferencesManager.setAppBlocked(app.packageName, false)
                }
                
                val updatedApps = allApps.map { it.copy(isBlocked = false) }
                allApps = updatedApps
                _filteredApps.value = updatedApps.filter(currentFilter)
                updateBlockedAppsCount()
                
            } catch (e: Exception) {
                Timber.e(e, "Failed to disable all apps")
            }
        }
    }

    private fun updateBlockedAppsCount() {
        val count = _filteredApps.value?.count { it.isBlocked } ?: 0
        _blockedAppsCount.value = count
    }

    fun refreshStats() {
        viewModelScope.launch {
            try {
                val totalBlocked = MainHook.getBlockedAdsCount()
                _totalAdsBlocked.value = totalBlocked
                
            } catch (e: Exception) {
                Timber.e(e, "Failed to refresh statistics")
            }
        }
    }

    fun resetStatistics() {
        viewModelScope.launch {
            try {
                MainHook.resetStats()
                preferencesManager.resetStatistics()
                _totalAdsBlocked.value = 0L
                
                Timber.d("Statistics reset")
                
            } catch (e: Exception) {
                Timber.e(e, "Failed to reset statistics")
            }
        }
    }

    fun exportLogs(context: Context) {
        viewModelScope.launch {
            try {
                val logs = generateLogsReport()
                val fileName = "adblocker_logs_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.txt"
                val file = File(context.getExternalFilesDir(null), fileName)
                
                FileUtils.writeTextToFile(file, logs)
                
                // Share the file
                val shareIntent = Intent().apply {
                    action = Intent.ACTION_SEND
                    type = "text/plain"
                    putExtra(Intent.EXTRA_STREAM, android.net.Uri.fromFile(file))
                    putExtra(Intent.EXTRA_SUBJECT, "AdBlocker Logs")
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share AdBlocker Logs"))
                
                Timber.d("Logs exported to ${file.absolutePath}")
                
            } catch (e: Exception) {
                Timber.e(e, "Failed to export logs")
            }
        }
    }

    private fun generateLogsReport(): String {
        val report = StringBuilder()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        
        report.appendLine("=== LSPosed AdBlocker Logs ===")
        report.appendLine("Generated: ${dateFormat.format(Date())}")
        report.appendLine()
        
        // Statistics
        report.appendLine("=== Statistics ===")
        report.appendLine("Total Ads Blocked: ${MainHook.getBlockedAdsCount()}")
        report.appendLine("Hooked Packages: ${MainHook.getHookedPackages().size}")
        report.appendLine("Blocked Apps: ${_blockedAppsCount.value}")
        report.appendLine()
        
        // Hooked packages
        report.appendLine("=== Hooked Packages ===")
        MainHook.getHookedPackages().forEach { pkg ->
            report.appendLine("- $pkg")
        }
        report.appendLine()
        
        // Blocked apps
        report.appendLine("=== Blocked Apps ===")
        _filteredApps.value?.filter { it.isBlocked }?.forEach { app ->
            report.appendLine("- ${app.label} (${app.packageName})")
        }
        report.appendLine()
        
        // Settings
        report.appendLine("=== Settings ===")
        report.appendLine("Auto-update enabled: ${preferencesManager.isAutoUpdateEnabled()}")
        report.appendLine("Debug mode: ${preferencesManager.isDebugMode()}")
        report.appendLine("ML detection: ${preferencesManager.isMLDetectionEnabled()}")
        report.appendLine()
        
        report.appendLine("=== End of Report ===")
        
        return report.toString()
    }

    private var currentFilter: (AppInfo) -> Boolean = { true }
}
