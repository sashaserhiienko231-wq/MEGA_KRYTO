package com.aiaddetector.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.os.SystemClock
import com.aiaddetector.data.DetectionResult
import com.aiaddetector.data.AdBoundingBox
import com.aiaddetector.utils.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.support.common.FileUtil
import org.tensorflow.lite.support.common.ops.NormalizeOp
import org.tensorflow.lite.support.image.ImageProcessor
import org.tensorflow.lite.support.image.TensorImage
import org.tensorflow.lite.support.image.ops.ResizeOp
import org.tensorflow.lite.support.label.TensorLabel
import org.tensorflow.lite.support.tensorbuffer.TensorBuffer
import timber.log.Timber
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.max
import kotlin.math.min

/**
 * TensorFlow Lite model for AI-powered ad detection
 * Uses lightweight CNN architecture optimized for mobile devices
 */
class AdDetectionModel private constructor(private val context: Context) {

    companion object {
        private const val TAG = "AdDetectionModel"
        private const val MODEL_FILE = "ad_detection_model.tflite"
        private const val LABELS_FILE = "ad_labels.txt"
        
        // Model input/output configuration
        private const val INPUT_SIZE = 416
        private const val INPUT_CHANNELS = 3
        private const val OUTPUT_CLASSES = 4 // Banner, Video, Native, Non-ad
        private const val OUTPUT_BOXES = 2535 // YOLOv4-tiny output
        private const val CONFIDENCE_THRESHOLD = 0.6f
        private const val IOU_THRESHOLD = 0.4f
        private const val MAX_DETECTIONS = 10
        
        // Class indices
        private const val CLASS_BANNER = 0
        private const val CLASS_VIDEO = 1
        private const val CLASS_NATIVE = 2
        private const val CLASS_NON_AD = 3
        
        @Volatile
        private var INSTANCE: AdDetectionModel? = null
        
        fun getInstance(context: Context): AdDetectionModel {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AdDetectionModel(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    private var interpreter: Interpreter? = null
    private var labels: List<String> = emptyList()
    private var imageProcessor: ImageProcessor? = null
    
    // Performance tracking
    private var totalInferences = 0L
    private var totalInferenceTime = 0L
    
    init {
        loadModel()
        loadLabels()
        setupImageProcessor()
    }

    private fun loadModel() {
        try {
            val modelBuffer = loadModelFile()
            val options = Interpreter.Options().apply {
                setNumThreads(4)
                setUseNNAPI(true) // Use Android NNAPI for acceleration
                setAllowFp16PrecisionForFp32(true) // Use half precision
            }
            
            interpreter = Interpreter(modelBuffer, options)
            Timber.d(TAG, "Model loaded successfully")
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to load model")
        }
    }

    private fun loadModelFile(): MappedByteBuffer {
        val assetFileDescriptor = context.assets.openFd(MODEL_FILE)
        val fileInputStream = FileInputStream(assetFileDescriptor.fileDescriptor)
        val fileChannel = fileInputStream.channel
        val startOffset = assetFileDescriptor.startOffset
        val declaredLength = assetFileDescriptor.declaredLength
        return fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength)
    }

    private fun loadLabels() {
        try {
            labels = FileUtil.loadLabels(context, LABELS_FILE)
            Timber.d(TAG, "Labels loaded: $labels")
        } catch (e: Exception) {
            Timber.e(e, "Failed to load labels")
            labels = listOf("Banner", "Video", "Native", "Non-ad")
        }
    }

    private fun setupImageProcessor() {
        imageProcessor = ImageProcessor.Builder()
            .add(ResizeOp(INPUT_SIZE, INPUT_SIZE, ResizeOp.ResizeMethod.BILINEAR))
            .add(NormalizeOp(0f, 255f))
            .build()
    }

    /**
     * Detect ads in the given bitmap using AI model
     */
    suspend fun detectAds(bitmap: Bitmap): DetectionResult = withContext(Dispatchers.Default) {
        val startTime = SystemClock.elapsedRealtime()
        
        try {
            // Preprocess image
            val tensorImage = preprocessImage(bitmap)
            
            // Prepare output buffers
            val outputBoxes = Array(1) { Array(OUTPUT_BOXES) { FloatArray(4) } }
            val outputClasses = Array(1) { FloatArray(OUTPUT_BOXES) }
            val outputScores = Array(1) { FloatArray(OUTPUT_BOXES) }
            val outputCount = IntArray(1)
            
            // Run inference
            val inputs = mapOf<String, Any>(
                "input_1" to tensorImage.buffer,
                "input_2" to intArrayOf(1) // Batch size
            )
            
            val outputs = mapOf<String, Any>(
                "output_1" to outputBoxes,
                "output_2" to outputClasses,
                "output_3" to outputScores,
                "output_4" to outputCount
            )
            
            interpreter?.runForMultipleInputsOutputs(inputs, outputs)
            
            // Process results
            val detections = processDetections(
                outputBoxes[0],
                outputClasses[0],
                outputScores[0],
                outputCount[0],
                bitmap.width,
                bitmap.height
            )
            
            val inferenceTime = SystemClock.elapsedRealtime() - startTime
            updatePerformanceStats(inferenceTime)
            
            DetectionResult(
                detections = detections,
                inferenceTimeMs = inferenceTime,
                confidenceThreshold = CONFIDENCE_THRESHOLD,
                inputSize = Pair(bitmap.width, bitmap.height),
                modelVersion = "1.0.0"
            )
            
        } catch (e: Exception) {
            Timber.e(e, "Error during ad detection")
            DetectionResult.empty()
        }
    }

    private fun preprocessImage(bitmap: Bitmap): TensorImage {
        val tensorImage = TensorImage.fromBitmap(bitmap)
        return imageProcessor?.process(tensorImage) ?: tensorImage
    }

    private fun processDetections(
        boxes: Array<FloatArray>,
        classes: FloatArray,
        scores: FloatArray,
        count: Int,
        imageWidth: Int,
        imageHeight: Int
    ): List<AdBoundingBox> {
        
        val detections = mutableListOf<AdBoundingBox>()
        
        for (i in 0 until min(count, MAX_DETECTIONS)) {
            val confidence = scores[i]
            
            if (confidence >= CONFIDENCE_THRESHOLD) {
                val classIndex = classes[i].toInt()
                val className = if (classIndex < labels.size) labels[classIndex] else "Unknown"
                
                // Convert normalized coordinates to pixel coordinates
                val box = boxes[i]
                val x1 = box[0] * imageWidth
                val y1 = box[1] * imageHeight
                val x2 = box[2] * imageWidth
                val y2 = box[3] * imageHeight
                
                // Clamp to image bounds
                val clampedX1 = max(0f, min(x1, imageWidth.toFloat()))
                val clampedY1 = max(0f, min(y1, imageHeight.toFloat()))
                val clampedX2 = max(0f, min(x2, imageWidth.toFloat()))
                val clampedY2 = max(0f, min(y2, imageHeight.toFloat()))
                
                val boundingBox = RectF(
                    clampedX1,
                    clampedY1,
                    clampedX2,
                    clampedY2
                )
                
                val adType = when (classIndex) {
                    CLASS_BANNER -> AdBoundingBox.AdType.BANNER
                    CLASS_VIDEO -> AdBoundingBox.AdType.VIDEO
                    CLASS_NATIVE -> AdBoundingBox.AdType.NATIVE
                    else -> AdBoundingBox.AdType.UNKNOWN
                }
                
                detections.add(
                    AdBoundingBox(
                        boundingBox = boundingBox,
                        confidence = confidence,
                        adType = adType,
                        className = className,
                        shouldBlock = confidence > CONFIDENCE_THRESHOLD && classIndex != CLASS_NON_AD
                    )
                )
            }
        }
        
        // Apply Non-Maximum Suppression to remove overlapping detections
        return applyNonMaxSuppression(detections)
    }

    private fun applyNonMaxSuppression(detections: List<AdBoundingBox>): List<AdBoundingBox> {
        if (detections.isEmpty()) return emptyList()
        
        val sortedDetections = detections.sortedByDescending { it.confidence }
        val selectedDetections = mutableListOf<AdBoundingBox>()
        
        for (detection in sortedDetections) {
            var shouldKeep = true
            
            for (selected in selectedDetections) {
                val iou = calculateIoU(detection.boundingBox, selected.boundingBox)
                if (iou > IOU_THRESHOLD) {
                    shouldKeep = false
                    break
                }
            }
            
            if (shouldKeep) {
                selectedDetections.add(detection)
            }
        }
        
        return selectedDetections
    }

    private fun calculateIoU(box1: RectF, box2: RectF): Float {
        val intersection = RectF()
        val success = intersection.setIntersect(box1, box2)
        
        if (!success) return 0f
        
        val intersectionArea = intersection.width() * intersection.height()
        val box1Area = box1.width() * box1.height()
        val box2Area = box2.width() * box2.height()
        val unionArea = box1Area + box2Area - intersectionArea
        
        return if (unionArea > 0) intersectionArea / unionArea else 0f
    }

    private fun updatePerformanceStats(inferenceTime: Long) {
        totalInferences++
        totalInferenceTime += inferenceTime
        
        if (totalInferences % 100 == 0) {
            val avgTime = totalInferenceTime.toFloat() / totalInferences
            Timber.d(TAG, "Average inference time: ${avgTime}ms over $totalInferences inferences")
        }
    }

    /**
     * Get model performance statistics
     */
    fun getPerformanceStats(): ModelStats {
        return ModelStats(
            totalInferences = totalInferences,
            averageInferenceTime = if (totalInferences > 0) totalInferenceTime.toFloat() / totalInferences else 0f,
            modelInputSize = Pair(INPUT_SIZE, INPUT_SIZE),
            outputClasses = OUTPUT_CLASSES,
            confidenceThreshold = CONFIDENCE_THRESHOLD
        )
    }

    /**
     * Close model and release resources
     */
    fun close() {
        try {
            interpreter?.close()
            interpreter = null
            Timber.d(TAG, "Model closed")
        } catch (e: Exception) {
            Timber.e(e, "Error closing model")
        }
    }

    data class ModelStats(
        val totalInferences: Long,
        val averageInferenceTime: Float,
        val modelInputSize: Pair<Int, Int>,
        val outputClasses: Int,
        val confidenceThreshold: Float
    )
}
