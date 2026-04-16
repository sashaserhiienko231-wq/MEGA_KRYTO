package com.aiaddetector.utils

import android.content.Context
import android.content.SharedPreferences
import timber.log.Timber
import kotlin.math.max
import kotlin.math.min

/**
 * Performance monitoring utility for AI detection
 */
class PerformanceMonitor private constructor(private val context: Context) {
    
    companion object {
        @Volatile
        private var INSTANCE: PerformanceMonitor? = null
        
        fun getInstance(context: Context): PerformanceMonitor {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PerformanceMonitor(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
    
    private val preferences: SharedPreferences = 
        context.getSharedPreferences("performance_stats", Context.MODE_PRIVATE)
    
    private var totalDetections = 0L
    private var totalDetectionTime = 0L
    private var currentBatteryLevel = 100
    private var thermalThrottlingActive = false
    
    /**
     * Record detection performance
     */
    fun recordDetection(detectionTime: Long, frameSize: Pair<Int, Int>, detectionsCount: Int) {
        totalDetections++
        totalDetectionTime += detectionTime
        
        // Store recent samples for adaptive performance
        storeRecentSample(detectionTime, frameSize, detectionsCount)
        
        // Check thermal throttling
        checkThermalThrottling()
        
        if (totalDetections % 100 == 0) {
            logPerformanceStats()
        }
    }
    
    private fun storeRecentSample(detectionTime: Long, frameSize: Pair<Int, Int>, detectionsCount: Int) {
        val key = "recent_sample_${System.currentTimeMillis()}"
        val value = "${detectionTime},${frameSize.first},${frameSize.second},${detectionsCount}"
        
        preferences.edit()
            .putString(key, value)
            .apply()
        
        // Keep only last 100 samples
        val allKeys = preferences.all.keys.filter { it.startsWith("recent_sample_") }
        if (allKeys.size > 100) {
            val oldestKeys = allKeys.sorted().take(allKeys.size - 100)
            oldestKeys.forEach { key ->
                preferences.edit().remove(key).apply()
            }
        }
    }
    
    private fun checkThermalThrottling() {
        val recentSamples = getRecentSamples(10)
        if (recentSamples.size >= 5) {
            val avgTime = recentSamples.map { it.detectionTime }.average()
            if (avgTime > 100) { // If average detection time > 100ms
                thermalThrottlingActive = true
                Timber.w("Thermal throttling activated")
            } else {
                thermalThrottlingActive = false
            }
        }
    }
    
    private fun logPerformanceStats() {
        val avgTime = if (totalDetections > 0) totalDetectionTime.toFloat() / totalDetections else 0f
        val fps = if (avgTime > 0) 1000f / avgTime else 0f
        
        Timber.i("Performance Stats - Detections: $totalDetections, Avg Time: ${avgTime}ms, FPS: $fps")
    }
    
    /**
     * Get performance statistics
     */
    fun getPerformanceStats(): PerformanceStats {
        val recentSamples = getRecentSamples(20)
        val avgDetectionTime = if (recentSamples.isNotEmpty()) {
            recentSamples.map { it.detectionTime }.average()
        } else 0.0
        
        val avgDetections = if (recentSamples.isNotEmpty()) {
            recentSamples.map { it.detectionsCount }.average()
        } else 0.0
        
        return PerformanceStats(
            totalDetections = totalDetections,
            averageDetectionTime = avgDetectionTime,
            currentFPS = if (avgDetectionTime > 0) 1000.0 / avgDetectionTime else 0.0,
            averageDetectionsPerFrame = avgDetections,
            thermalThrottlingActive = thermalThrottlingActive,
            batteryLevel = currentBatteryLevel
        )
    }
    
    private fun getRecentSamples(count: Int): List<DetectionSample> {
        val allKeys = preferences.all.keys
            .filter { it.startsWith("recent_sample_") }
            .sortedDescending()
            .take(count)
        
        return allKeys.mapNotNull { key ->
            val value = preferences.getString(key, null)
            value?.let { parseSample(it) }
        }
    }
    
    private fun parseSample(value: String): DetectionSample {
        val parts = value.split(",")
        return DetectionSample(
            detectionTime = parts[0].toLong(),
            frameWidth = parts[1].toInt(),
            frameHeight = parts[2].toInt(),
            detectionsCount = parts[3].toInt()
        )
    }
    
    /**
     * Reset performance statistics
     */
    fun resetStats() {
        totalDetections = 0L
        totalDetectionTime = 0L
        thermalThrottlingActive = false
        
        // Clear stored samples
        val allKeys = preferences.all.keys.filter { it.startsWith("recent_sample_") }
        preferences.edit().apply {
            allKeys.forEach { remove(it) }
            apply()
        }
        
        Timber.i("Performance statistics reset")
    }
    
    data class PerformanceStats(
        val totalDetections: Long,
        val averageDetectionTime: Double,
        val currentFPS: Double,
        val averageDetectionsPerFrame: Double,
        val thermalThrottlingActive: Boolean,
        val batteryLevel: Int
    )
    
    private data class DetectionSample(
        val detectionTime: Long,
        val frameWidth: Int,
        val frameHeight: Int,
        val detectionsCount: Int
    )
}
