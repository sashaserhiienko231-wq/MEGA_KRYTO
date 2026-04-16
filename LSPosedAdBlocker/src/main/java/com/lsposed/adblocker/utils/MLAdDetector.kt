package com.lsposed.adblocker.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.ObjectDetector
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap

/**
 * Machine Learning-based ad detection using ML Kit
 * Provides intelligent detection of ad elements that might not match traditional patterns
 */
class MLAdDetector private constructor(context: Context) {

    companion object {
        @Volatile
        private var INSTANCE: MLAdDetector? = null
        
        fun getInstance(context: Context): MLAdDetector {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: MLAdDetector(context.applicationContext).also { INSTANCE = it }
            }
        }
        
        // Ad-related labels that ML Kit might detect
        private val AD_LABELS = setOf(
            "advertisement", "ad", "banner", "logo", "text", "button",
            "image", "graphic", "poster", "sign", "label", "sticker"
        )
        
        // Suspicious object configurations
        private data class SuspiciousConfig(
            val aspectRatio: Float,
            val position: String, // "top", "bottom", "center", "overlay"
            val size: String, // "small", "medium", "large"
            val confidence: Float
        )
        
        private val SUSPICIOUS_CONFIGS = listOf(
            SuspiciousConfig(6.4f, "bottom", "small", 0.8f),  // 320x50 banner
            SuspiciousConfig(8.09f, "bottom", "medium", 0.8f), // 728x90 banner
            SuspiciousConfig(1.2f, "center", "medium", 0.7f),  // 300x250 rectangle
            SuspiciousConfig(7.8f, "top", "small", 0.7f),     // 468x60 banner
            SuspiciousConfig(0.267f, "side", "medium", 0.6f), // 160x600 skyscraper
            SuspiciousConfig(1.0f, "overlay", "large", 0.9f)   // Square overlay
        )
    }

    private val objectDetector: ObjectDetector
    private val detectionCache = ConcurrentHashMap<String, Boolean>()
    private var isMLAvailable = true

    init {
        try {
            val options = ObjectDetectorOptions.Builder()
                .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE)
                .enableMultipleObjects()
                .enableClassification()
                .build()

            objectDetector = ObjectDetection.getClient(options)
            
            // Test ML Kit availability
            testMLAvailability()
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to initialize ML Kit Object Detection")
            isMLAvailable = false
        }
    }

    private fun testMLAvailability() {
        try {
            // Create a dummy image to test ML Kit
            val dummyBitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.RGB_565)
            val image = InputImage.fromBitmap(dummyBitmap, 0)
            
            objectDetector.process(image)
                .addOnSuccessListener { 
                    Timber.d("ML Kit Object Detection is available")
                }
                .addOnFailureListener { e ->
                    Timber.e(e, "ML Kit Object Detection failed")
                    isMLAvailable = false
                }
                
        } catch (e: Exception) {
            Timber.e(e, "ML Kit not available on this device")
            isMLAvailable = false
        }
    }

    /**
     * Detect if a view is likely an ad using ML analysis
     */
    fun detectAd(view: View): Boolean {
        if (!isMLAvailable) {
            return false
        }

        // Check cache first
        val cacheKey = "${view.javaClass.simpleName}_${view.width}_${view.height}"
        detectionCache[cacheKey]?.let { return it }

        return try {
            val bitmap = captureViewBitmap(view) ?: return false
            val isAd = analyzeBitmapForAds(bitmap, view)
            
            // Cache result
            detectionCache[cacheKey] = isAd
            
            isAd
            
        } catch (e: Exception) {
            Timber.e(e, "ML ad detection failed")
            false
        }
    }

    private fun captureViewBitmap(view: View): Bitmap? {
        return try {
            view.isDrawingCacheEnabled = true
            val bitmap = Bitmap.createBitmap(view.drawingCache)
            view.isDrawingCacheEnabled = false
            bitmap
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to capture view bitmap")
            null
        }
    }

    private fun analyzeBitmapForAds(bitmap: Bitmap, view: View): Boolean {
        return try {
            val image = InputImage.fromBitmap(bitmap, 0)
            
            var isAdDetected = false
            
            objectDetector.process(image)
                .addOnSuccessListener { detectedObjects ->
                    isAdDetected = analyzeDetectedObjects(detectedObjects, view, bitmap)
                }
                .addOnFailureListener { e ->
                    Timber.e(e, "Object detection failed")
                }
            
            // Wait for processing (in production, use proper async handling)
            Thread.sleep(100)
            
            isAdDetected
            
        } catch (e: Exception) {
            Timber.e(e, "Bitmap analysis failed")
            false
        }
    }

    private fun analyzeDetectedObjects(
        detectedObjects: List<com.google.mlkit.vision.objects.DetectedObject>,
        view: View,
        bitmap: Bitmap
    ): Boolean {
        try {
            for (obj in detectedObjects) {
                val boundingBox = obj.boundingBox
                val labels = obj.labels
                
                // Check if object has ad-related labels
                val hasAdLabels = labels.any { label ->
                    AD_LABELS.contains(label.text.lowercase())
                }
                
                if (hasAdLabels) {
                    // Analyze position and size
                    if (isSuspiciousConfiguration(boundingBox, view, bitmap)) {
                        Timber.d("ML detected ad: ${labels.map { it.text }}")
                        return true
                    }
                }
                
                // Check for suspicious patterns even without ad labels
                if (isSuspiciousPositioning(boundingBox, view, bitmap)) {
                    Timber.d("ML detected suspicious positioning")
                    return true
                }
            }
            
            return false
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to analyze detected objects")
            return false
        }
    }

    private fun isSuspiciousConfiguration(
        boundingBox: Rect,
        view: View,
        bitmap: Bitmap
    ): Boolean {
        val width = boundingBox.width().toFloat()
        val height = boundingBox.height().toFloat()
        
        if (width <= 0 || height <= 0) return false
        
        val aspectRatio = width / height
        val position = getPosition(boundingBox, bitmap)
        val size = getSize(width, height, bitmap)
        
        return SUSPICIOUS_CONFIGS.any { config ->
            val aspectMatch = Math.abs(config.aspectRatio - aspectRatio) < 0.5f
            val positionMatch = config.position == position
            val sizeMatch = config.size == size
            
            aspectMatch && (positionMatch || sizeMatch)
        }
    }

    private fun isSuspiciousPositioning(
        boundingBox: Rect,
        view: View,
        bitmap: Bitmap
    ): Boolean {
        val bitmapWidth = bitmap.width.toFloat()
        val bitmapHeight = bitmap.height.toFloat()
        
        val boxWidth = boundingBox.width().toFloat()
        val boxHeight = boundingBox.height().toFloat()
        val boxX = boundingBox.left.toFloat()
        val boxY = boundingBox.top.toFloat()
        
        // Check for overlay (covers significant portion)
        val coverageRatio = (boxWidth * boxHeight) / (bitmapWidth * bitmapHeight)
        if (coverageRatio > 0.3f) {
            return true
        }
        
        // Check for bottom banner position
        if (boxY + boxHeight > bitmapHeight * 0.8f && boxHeight < bitmapHeight * 0.2f) {
            return true
        }
        
        // Check for top banner position
        if (boxY < bitmapHeight * 0.2f && boxHeight < bitmapHeight * 0.2f) {
            return true
        }
        
        // Check for center overlay
        val centerX = bitmapWidth / 2f
        val centerY = bitmapHeight / 2f
        val boxCenterX = boxX + boxWidth / 2f
        val boxCenterY = boxY + boxHeight / 2f
        
        val distanceFromCenter = Math.sqrt(
            Math.pow((boxCenterX - centerX).toDouble(), 2.0) +
            Math.pow((boxCenterY - centerY).toDouble(), 2.0)
        )
        
        if (distanceFromCenter < Math.min(bitmapWidth, bitmapHeight) * 0.1f) {
            return true
        }
        
        return false
    }

    private fun getPosition(boundingBox: Rect, bitmap: Bitmap): String {
        val bitmapHeight = bitmap.height
        val boxY = boundingBox.top
        val boxHeight = boundingBox.height()
        
        return when {
            boxY < bitmapHeight * 0.2f -> "top"
            boxY + boxHeight > bitmapHeight * 0.8f -> "bottom"
            else -> "center"
        }
    }

    private fun getSize(width: Float, height: Float, bitmap: Bitmap): String {
        val bitmapArea = bitmap.width * bitmap.height
        val boxArea = width * height
        val ratio = boxArea / bitmapArea
        
        return when {
            ratio < 0.1f -> "small"
            ratio < 0.3f -> "medium"
            else -> "large"
        }
    }

    /**
     * Batch analyze multiple views for ads
     */
    fun analyzeViews(views: List<View>): Map<View, Boolean> {
        val results = mutableMapOf<View, Boolean>()
        
        views.forEach { view ->
            results[view] = detectAd(view)
        }
        
        return results
    }

    /**
     * Clear the detection cache
     */
    fun clearCache() {
        detectionCache.clear()
    }

    /**
     * Check if ML detection is available
     */
    fun isAvailable(): Boolean = isMLAvailable

    /**
     * Get statistics about ML detection
     */
    fun getStatistics(): Map<String, Any> {
        return mapOf(
            "cache_size" to detectionCache.size,
            "ml_available" to isMLAvailable,
            "suspicious_configs" to SUSPICIOUS_CONFIGS.size
        )
    }
}
