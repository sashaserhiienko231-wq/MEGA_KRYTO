package com.aiaddetector.data

import android.graphics.RectF

/**
 * Data class representing the result of AI ad detection
 */
data class DetectionResult(
    val detections: List<AdBoundingBox>,
    val inferenceTimeMs: Long,
    val confidenceThreshold: Float,
    val inputSize: Pair<Int, Int>,
    val modelVersion: String
) {
    companion object {
        fun empty() = DetectionResult(
            detections = emptyList(),
            inferenceTimeMs = 0L,
            confidenceThreshold = 0.6f,
            inputSize = Pair(0, 0),
            modelVersion = "1.0.0"
        )
    }
}

/**
 * Data class representing a detected ad bounding box
 */
data class AdBoundingBox(
    val boundingBox: RectF,
    val confidence: Float,
    val adType: AdType,
    val className: String,
    val shouldBlock: Boolean
) {
    enum class AdType {
        BANNER, VIDEO, NATIVE, UNKNOWN
    }
}

/**
 * Data class representing training samples for model training
 */
data class TrainingSample(
    val image: android.graphics.Bitmap,
    val label: String,
    val boundingBox: RectF
)
