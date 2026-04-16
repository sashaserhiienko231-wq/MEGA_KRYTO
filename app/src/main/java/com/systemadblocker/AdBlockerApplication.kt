package com.systemadblocker

import android.app.Application
import androidx.work.Configuration
import androidx.work.WorkManager
import com.systemadblocker.database.AdsDatabase
import com.systemadblocker.database.repository.AdsRepository
import com.systemadblocker.database.repository.BlocklistRepository
import com.systemadblocker.database.repository.StatsRepository
import com.systemadblocker.database.repository.WhitelistRepository
import com.systemadblocker.network.BlocklistManager
import com.systemadblocker.root.RootManager
import com.systemadblocker.utils.PreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber

class AdBlockerApplication : Application(), Configuration.Provider {

    // Database
    lateinit var database: AdsDatabase
        private set
    
    // Repositories
    lateinit var adsRepository: AdsRepository
        private set
    lateinit var blocklistRepository: BlocklistRepository
        private set
    lateinit var statsRepository: StatsRepository
        private set
    lateinit var whitelistRepository: WhitelistRepository
        private set
    
    // Managers
    lateinit var rootManager: RootManager
        private set
    lateinit var blocklistManager: BlocklistManager
        private set
    lateinit var preferencesManager: PreferencesManager
        private set

    private val applicationScope = CoroutineScope(Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        
        try {
            // Initialize Timber logging
            if (BuildConfig.DEBUG) {
                Timber.plant(Timber.DebugTree())
            }
            
            initializeComponents()
            setupWorkManager()
            
            Timber.d("AdBlockerApplication initialized successfully")
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to initialize AdBlockerApplication")
            // Fallback to safe mode
            enableSafeMode()
        }
    }

    private fun initializeComponents() {
        // Initialize database
        database = AdsDatabase.getDatabase(this)
        
        // Initialize repositories
        adsRepository = AdsRepository(database.adsDao())
        blocklistRepository = BlocklistRepository(database.blocklistDao())
        statsRepository = StatsRepository(database.statsDao())
        whitelistRepository = WhitelistRepository(database.whitelistDao())
        
        // Initialize managers
        preferencesManager = PreferencesManager(this)
        rootManager = RootManager(this, preferencesManager)
        blocklistManager = BlocklistManager(this, blocklistRepository, rootManager)
        
        // Initialize on app start
        applicationScope.launch {
            initializeApp()
        }
    }

    private suspend fun initializeApp() {
        try {
            // Check root access on startup
            rootManager.checkRootAccess()
            
            // Initialize blocklists if needed
            if (preferencesManager.isFirstRun()) {
                blocklistManager.initializeDefaultBlocklists()
                preferencesManager.setFirstRun(false)
            }
            
            // Restore ad blocking state if it was enabled
            if (preferencesManager.isAdBlockingEnabled()) {
                rootManager.restoreAdBlockingState()
            }
            
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun setupWorkManager() {
        // WorkManager is initialized automatically
        // Configuration is provided by getWorkManagerConfiguration()
    }

    override fun getWorkManagerConfiguration(): Configuration {
        return Configuration.Builder()
            .setMinimumLoggingLevel(if (BuildConfig.DEBUG) android.util.Log.DEBUG else android.util.Log.ERROR)
            .build()
    }

    private fun enableSafeMode() {
        try {
            preferencesManager.setSafeModeEnabled(true)
            Timber.w("Safe mode enabled due to initialization failure")
        } catch (e: Exception) {
            Timber.e(e, "Failed to enable safe mode")
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: AdBlockerApplication? = null

        fun getInstance(): AdBlockerApplication {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AdBlockerApplication().also { INSTANCE = it }
            }
        }
    }
}
