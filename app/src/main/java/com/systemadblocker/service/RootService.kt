package com.systemadblocker.service

import android.app.Service
import android.content.Intent
import android.os.IBinder
import com.systemadblocker.root.RootManager
import com.systemadblocker.utils.PreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Root service for system-level ad blocking
 */
class RootService : Service() {

    companion object {
        private const val TAG = "RootService"
        
        @Volatile
        private var INSTANCE: RootService? = null
        
        fun getInstance(): RootService? = INSTANCE
    }

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var rootManager: RootManager
    private lateinit var preferencesManager: PreferencesManager

    override fun onCreate() {
        super.onCreate()
        INSTANCE = this
        
        try {
            rootManager = RootManager(this, PreferencesManager(this))
            preferencesManager = PreferencesManager(this)
            
            Timber.d("RootService created")
            
        } catch (e: Exception) {
            Timber.e(e, "Error initializing RootService")
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            when (intent?.action) {
                ACTION_ENABLE_ROOT -> enableRootBlocking()
                ACTION_DISABLE_ROOT -> disableRootBlocking()
                ACTION_CHECK_ROOT -> checkRootAccess()
                else -> checkRootAccess()
            }
        } catch (e: Exception) {
            Timber.e(e, "Error in RootService onStartCommand")
        }
        
        return START_STICKY
    }

    private fun enableRootBlocking() {
        serviceScope.launch {
            try {
                val success = rootManager.enableAdBlocking()
                if (success) {
                    preferencesManager.setAdBlockingEnabled(true)
                    Timber.d("Root blocking enabled successfully")
                } else {
                    Timber.e("Failed to enable root blocking")
                }
            } catch (e: Exception) {
                Timber.e(e, "Error enabling root blocking")
            }
        }
    }

    private fun disableRootBlocking() {
        serviceScope.launch {
            try {
                val success = rootManager.disableAdBlocking()
                if (success) {
                    preferencesManager.setAdBlockingEnabled(false)
                    Timber.d("Root blocking disabled successfully")
                } else {
                    Timber.e("Failed to disable root blocking")
                }
            } catch (e: Exception) {
                Timber.e(e, "Error disabling root blocking")
            }
        }
    }

    private fun checkRootAccess() {
        serviceScope.launch {
            try {
                val hasRoot = rootManager.checkRootAccess()
                preferencesManager.setRootGranted(hasRoot)
                
                if (hasRoot) {
                    Timber.d("Root access confirmed")
                } else {
                    Timber.w("Root access not available")
                }
                
            } catch (e: Exception) {
                Timber.e(e, "Error checking root access")
                preferencesManager.setRootGranted(false)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        
        try {
            serviceScope.cancel()
            INSTANCE = null
            Timber.d("RootService destroyed")
        } catch (e: Exception) {
            Timber.e(e, "Error destroying RootService")
        }
    }

    companion object {
        const val ACTION_ENABLE_ROOT = "com.systemadblocker.ENABLE_ROOT"
        const val ACTION_DISABLE_ROOT = "com.systemadblocker.DISABLE_ROOT"
        const val ACTION_CHECK_ROOT = "com.systemadblocker.CHECK_ROOT"
    }
}
