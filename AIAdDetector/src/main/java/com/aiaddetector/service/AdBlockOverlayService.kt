package com.aiaddetector.service

import android.app.Service
import android.content.Intent
import android.os.IBinder
import timber.log.Timber

/**
 * Service for managing ad block overlays
 */
class AdBlockOverlayService : Service() {
    
    companion object {
        private const val TAG = "AdBlockOverlayService"
    }
    
    override fun onCreate() {
        super.onCreate()
        Timber.d("AdBlockOverlayService created")
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }
    
    override fun onBind(intent: Intent?): IBinder? = null
    
    override fun onDestroy() {
        super.onDestroy()
        Timber.d("AdBlockOverlayService destroyed")
    }
}
