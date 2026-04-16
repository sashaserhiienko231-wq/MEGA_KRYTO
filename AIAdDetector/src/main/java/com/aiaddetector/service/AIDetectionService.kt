package com.aiaddetector.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.*
import android.widget.FrameLayout
import androidx.core.app.NotificationCompat
import com.aiaddetector.R
import com.aiaddetector.data.AdBoundingBox
import com.aiaddetector.data.DetectionResult
import com.aiaddetector.ml.AdDetectionModel
import com.aiaddetector.ui.overlay.AdBlockOverlay
import com.aiaddetector.utils.AccessibilityUtils
import com.aiaddetector.utils.PerformanceMonitor
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap

/**
 * AI-powered ad detection service
 * Processes screen frames in real-time and blocks detected ads
 */
class AIDetectionService : Service() {

    companion object {
        private const val TAG = "AIDetectionService"
        private const val NOTIFICATION_ID = 1002
        private const val DETECTION_INTERVAL_MS = 500L // 2 FPS for AI processing
        private const val MAX_OVERLAYS = 10
        
        @Volatile
        private var INSTANCE: AIDetectionService? = null
        
        fun getInstance(): AIDetectionService? = INSTANCE
        
        // Detected ads tracking
        private val activeOverlays = ConcurrentHashMap<String, AdBlockOverlay>()
        private val detectionHistory = mutableListOf<AdBoundingBox>()
    }

    private var windowManager: WindowManager? = null
    private var adDetectionModel: AdDetectionModel? = null
    private var overlayContainer: FrameLayout? = null
    private var performanceMonitor: PerformanceMonitor? = null
    
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var detectionJob: Job? = null
    private var overlayCleanupJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        INSTANCE = this
        
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        adDetectionModel = AdDetectionModel.getInstance(this)
        performanceMonitor = PerformanceMonitor.getInstance(this)
        
        setupOverlayContainer()
        startForegroundService()
        startDetectionLoop()
        
        Log.d(TAG, "AIDetectionService created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_DETECTION -> {
                startDetectionLoop()
            }
            ACTION_STOP_DETECTION -> {
                stopDetectionLoop()
            }
            ACTION_UPDATE_SETTINGS -> {
                updateDetectionSettings()
            }
            else -> {
                Log.w(TAG, "Unknown action: ${intent?.action}")
            }
        }
        
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun setupOverlayContainer() {
        overlayContainer = FrameLayout(this).apply {
            layoutParams = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                },
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            )
        }
        
        try {
            windowManager?.addView(overlayContainer, overlayContainer?.layoutParams)
            Log.d(TAG, "Overlay container added")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to add overlay container", e)
        }
    }

    private fun startDetectionLoop() {
        detectionJob?.cancel()
        
        detectionJob = serviceScope.launch {
            // Collect screen frames from ScreenCaptureService
            ScreenCaptureService.screenFrameFlow
                .debounce(DETECTION_INTERVAL_MS)
                .collect { bitmap ->
                    try {
                        processScreenFrame(bitmap)
                    } catch (e: Exception) {
                        Timber.e(e, "Error processing screen frame")
                    }
                }
        }
        
        Log.d(TAG, "Detection loop started")
    }

    private suspend fun processScreenFrame(bitmap: Bitmap) {
        val startTime = System.currentTimeMillis()
        
        try {
            // Run AI detection
            val detectionResult = adDetectionModel?.detectAds(bitmap)
                ?: DetectionResult.empty()
            
            // Process detected ads
            if (detectionResult.detections.isNotEmpty()) {
                processDetections(detectionResult)
            }
            
            // Update performance metrics
            performanceMonitor?.recordDetection(
                detectionTime = System.currentTimeMillis() - startTime,
                frameSize = Pair(bitmap.width, bitmap.height),
                detectionsCount = detectionResult.detections.size
            )
            
        } catch (e: Exception) {
            Timber.e(e, "Error in AI detection")
        }
    }

    private suspend fun processDetections(result: DetectionResult) {
        withContext(Dispatchers.Main) {
            try {
                // Remove expired overlays
                cleanupExpiredOverlays()
                
                // Process new detections
                result.detections.forEach { detection ->
                    if (detection.shouldBlock) {
                        handleDetectedAd(detection)
                    }
                }
                
                // Limit overlay count
                if (activeOverlays.size > MAX_OVERLAYS) {
                    cleanupOldestOverlays()
                }
                
            } catch (e: Exception) {
                Timber.e(e, "Error processing detections")
            }
        }
    }

    private suspend fun handleDetectedAd(detection: AdBoundingBox) {
        withContext(Dispatchers.Main) {
            try {
                // Check if we already have an overlay for this area
                val overlayKey = generateOverlayKey(detection)
                
                if (!activeOverlays.containsKey(overlayKey)) {
                    // Create appropriate action based on ad type
                    when (detection.adType) {
                        AdBoundingBox.AdType.BANNER -> handleBannerAd(detection, overlayKey)
                        AdBoundingBox.AdType.VIDEO -> handleVideoAd(detection, overlayKey)
                        AdBoundingBox.AdType.NATIVE -> handleNativeAd(detection, overlayKey)
                        else -> handleGenericAd(detection, overlayKey)
                    }
                    
                    // Add to history
                    detectionHistory.add(detection)
                    if (detectionHistory.size > 100) {
                        detectionHistory.removeAt(0)
                    }
                }
                
            } catch (e: Exception) {
                Timber.e(e, "Error handling detected ad")
            }
        }
    }

    private fun handleBannerAd(detection: AdBoundingBox, overlayKey: String) {
        // Create overlay to hide banner
        val overlay = AdBlockOverlay.createBannerOverlay(
            context = this,
            boundingBox = detection.boundingBox,
            onBlock = { removeOverlay(overlayKey) }
        )
        
        addOverlay(overlayKey, overlay)
        Timber.d("Blocked banner ad: ${detection.className}")
    }

    private fun handleVideoAd(detection: AdBoundingBox, overlayKey: String) {
        // Try to find and click "Skip" button, or mute video
        val overlay = AdBlockOverlay.createVideoOverlay(
            context = this,
            boundingBox = detection.boundingBox,
            onSkip = { 
                AccessibilityUtils.performSkipAction()
                removeOverlay(overlayKey)
            },
            onMute = {
                AccessibilityUtils.performMuteAction()
            },
            onBlock = { removeOverlay(overlayKey) }
        )
        
        addOverlay(overlayKey, overlay)
        Timber.d("Blocked video ad: ${detection.className}")
    }

    private fun handleNativeAd(detection: AdBoundingBox, overlayKey: String) {
        // Hide native ad with blur effect
        val overlay = AdBlockOverlay.createNativeOverlay(
            context = this,
            boundingBox = detection.boundingBox,
            onBlock = { removeOverlay(overlayKey) }
        )
        
        addOverlay(overlayKey, overlay)
        Timber.d("Blocked native ad: ${detection.className}")
    }

    private fun handleGenericAd(detection: AdBoundingBox, overlayKey: String) {
        // Generic ad blocking
        val overlay = AdBlockOverlay.createGenericOverlay(
            context = this,
            boundingBox = detection.boundingBox,
            onBlock = { removeOverlay(overlayKey) }
        )
        
        addOverlay(overlayKey, overlay)
        Timber.d("Blocked generic ad: ${detection.className}")
    }

    private fun addOverlay(key: String, overlay: AdBlockOverlay) {
        try {
            overlayContainer?.addView(overlay.getView())
            activeOverlays[key] = overlay
            
            // Auto-remove after timeout
            serviceScope.launch {
                delay(30000L) // 30 seconds
                removeOverlay(key)
            }
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to add overlay")
        }
    }

    private fun removeOverlay(key: String) {
        try {
            activeOverlays[key]?.let { overlay ->
                overlayContainer?.removeView(overlay.getView())
                overlay.cleanup()
                activeOverlays.remove(key)
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to remove overlay")
        }
    }

    private fun cleanupExpiredOverlays() {
        val expiredKeys = activeOverlays.filter { (_, overlay) ->
            overlay.isExpired()
        }.keys
        
        expiredKeys.forEach { key ->
            removeOverlay(key)
        }
    }

    private fun cleanupOldestOverlays() {
        val sortedOverlays = activeOverlays.toList()
            .sortedBy { (_, overlay) -> overlay.getCreationTime() }
        
        val toRemove = sortedOverlays.take(
            activeOverlays.size - MAX_OVERLAYS
        ).map { it.first }
        
        toRemove.forEach { key ->
            removeOverlay(key)
        }
    }

    private fun generateOverlayKey(detection: AdBoundingBox): String {
        return "${detection.boundingBox.left.toInt()}_${detection.boundingBox.top.toInt()}_${System.currentTimeMillis()}"
    }

    private fun updateDetectionSettings() {
        // Update model settings based on user preferences
        // This would integrate with SharedPreferences
    }

    private fun stopDetectionLoop() {
        detectionJob?.cancel()
        Log.d(TAG, "Detection loop stopped")
    }

    private fun startForegroundService() {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.ai_detection_service))
            .setContentText(getString(R.string.ai_detection_active))
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
        
        startForeground(NOTIFICATION_ID, notification)
    }

    override fun onDestroy() {
        super.onDestroy()
        
        stopDetectionLoop()
        
        // Clean up all overlays
        activeOverlays.keys.forEach { key ->
            removeOverlay(key)
        }
        
        // Remove overlay container
        try {
            windowManager?.removeView(overlayContainer)
        } catch (e: Exception) {
            Timber.e(e, "Error removing overlay container")
        }
        
        // Close model
        adDetectionModel?.close()
        
        serviceScope.cancel()
        INSTANCE = null
        
        Log.d(TAG, "AIDetectionService destroyed")
    }

    /**
     * Get current detection statistics
     */
    fun getDetectionStats(): DetectionStats {
        return DetectionStats(
            activeOverlays = activeOverlays.size,
            totalDetections = detectionHistory.size,
            averageConfidence = if (detectionHistory.isNotEmpty()) {
                detectionHistory.map { it.confidence }.average().toFloat()
            } else 0f,
            modelStats = adDetectionModel?.getPerformanceStats()
        )
    }

    data class DetectionStats(
        val activeOverlays: Int,
        val totalDetections: Int,
        val averageConfidence: Float,
        val modelStats: AdDetectionModel.ModelStats?
    )

    companion object {
        const val ACTION_START_DETECTION = "com.aiaddetector.START_DETECTION"
        const val ACTION_STOP_DETECTION = "com.aiaddetector.STOP_DETECTION"
        const val ACTION_UPDATE_SETTINGS = "com.aiaddetector.UPDATE_SETTINGS"
        const val CHANNEL_ID = "ai_detection_channel"
    }
}
