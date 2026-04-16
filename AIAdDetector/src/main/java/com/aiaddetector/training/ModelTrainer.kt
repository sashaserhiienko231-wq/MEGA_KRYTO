package com.aiaddetector.training

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.aiaddetector.data.TrainingSample
import com.aiaddetector.utils.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.tensorflow.lite.support.common.FileUtil
import org.tensorflow.lite.support.label.TensorLabel
import java.io.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.random.Random

/**
 * Model training utilities for AI ad detection
 * Provides data augmentation and model training capabilities
 */
class ModelTrainer private constructor(private val context: Context) {

    companion object {
        private const val TAG = "ModelTrainer"
        private const val TRAINING_DATA_DIR = "training_data"
        private const val SAMPLES_PER_CLASS = 1000
        private const val VALIDATION_SPLIT = 0.2f
        
        @Volatile
        private var INSTANCE: ModelTrainer? = null
        
        fun getInstance(context: Context): ModelTrainer {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ModelTrainer(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    private val trainingSamples = mutableListOf<TrainingSample>()
    private val validationSamples = mutableListOf<TrainingSample>()
    
    /**
     * Initialize training dataset
     */
    suspend fun initializeDataset() = withContext(Dispatchers.IO) {
        try {
            // Load pre-labeled training data
            loadPreLabeledData()
            
            // Generate synthetic samples
            generateSyntheticSamples()
            
            // Split into training and validation
            splitDataset()
            
            Log.d(TAG, "Dataset initialized: ${trainingSamples.size} training, ${validationSamples.size} validation")
            
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize dataset", e)
        }
    }

    private suspend fun loadPreLabeledData() = withContext(Dispatchers.IO) {
        try {
            val assets = context.assets
            val trainingFiles = assets.list(TRAINING_DATA_DIR) ?: emptyArray()
            
            trainingFiles.forEach { fileName ->
                if (fileName.endsWith(".jpg") || fileName.endsWith(".png")) {
                    val bitmap = BitmapFactory.decodeStream(assets.open("$TRAINING_DATA_DIR/$fileName"))
                    val label = extractLabelFromFileName(fileName)
                    
                    bitmap?.let {
                        val sample = TrainingSample(
                            image = it,
                            label = label,
                            boundingBox = extractBoundingBoxFromFileName(fileName)
                        )
                        trainingSamples.add(sample)
                    }
                }
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load pre-labeled data", e)
        }
    }

    private suspend fun generateSyntheticSamples() = withContext(Dispatchers.Default) {
        try {
            // Generate synthetic banner ads
            generateSyntheticBanners()
            
            // Generate synthetic video ads
            generateSyntheticVideoAds()
            
            // Generate synthetic native ads
            generateSyntheticNativeAds()
            
            // Generate negative samples (non-ads)
            generateNegativeSamples()
            
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate synthetic samples", e)
        }
    }

    private fun generateSyntheticBanners() {
        val bannerTemplates = listOf(
            "320x50", "728x90", "468x60", "300x250"
        )
        
        repeat(SAMPLES_PER_CLASS / bannerTemplates.size) { index ->
            bannerTemplates.forEach { template ->
                val (width, height) = template.split("x").map { it.toInt() }
                val bitmap = createSyntheticBanner(width, height)
                val sample = TrainingSample(
                    image = bitmap,
                    label = "banner",
                    boundingBox = android.graphics.RectF(0f, 0f, width.toFloat(), height.toFloat())
                )
                trainingSamples.add(sample)
            }
        }
    }

    private fun createSyntheticBanner(width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        
        // Background gradient
        val gradient = android.graphics.LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            intArrayOf(
                Color.parseColor("#4285F4"),
                Color.parseColor("#34A853")
            ),
            null,
            android.graphics.Shader.TileMode.CLAMP
        )
        val paint = android.graphics.Paint().apply {
            shader = gradient
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        
        // Add text
        val textPaint = android.graphics.Paint().apply {
            color = Color.WHITE
            textSize = (height * 0.6f).coerceAtMost(24f)
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
        
        val texts = listOf("Install Now", "Download", "Get Started", "Learn More")
        val text = texts[Random.nextInt(texts.size)]
        canvas.drawText(
            text,
            width / 2f,
            height / 2f + textPaint.textSize / 3,
            textPaint
        )
        
        // Add button
        val buttonPaint = android.graphics.Paint().apply {
            color = Color.parseColor("#FF5722")
            isAntiAlias = true
        }
        
        val buttonWidth = width * 0.3f
        val buttonHeight = height * 0.6f
        val buttonLeft = width - buttonWidth - 10f
        val buttonTop = (height - buttonHeight) / 2f
        
        canvas.drawRoundRect(
            buttonLeft,
            buttonTop,
            buttonLeft + buttonWidth,
            buttonTop + buttonHeight,
            8f, 8f,
            buttonPaint
        )
        
        return bitmap
    }

    private fun generateSyntheticVideoAds() {
        repeat(SAMPLES_PER_CLASS / 4) {
            val width = 300
            val height = 250
            val bitmap = createSyntheticVideoAd(width, height)
            val sample = TrainingSample(
                image = bitmap,
                label = "video",
                boundingBox = android.graphics.RectF(0f, 0f, width.toFloat(), height.toFloat())
            )
            trainingSamples.add(sample)
        }
    }

    private fun createSyntheticVideoAd(width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        
        // Dark background
        canvas.drawColor(Color.parseColor("#212121"))
        
        // Play button overlay
        val buttonPaint = android.graphics.Paint().apply {
            color = Color.parseColor("#BBFFFFFF")
            isAntiAlias = true
        }
        
        val buttonRadius = min(width, height) * 0.2f
        val buttonX = width / 2f
        val buttonY = height / 2f
        
        canvas.drawCircle(buttonX, buttonY, buttonRadius, buttonPaint)
        
        // Play triangle
        val trianglePaint = android.graphics.Paint().apply {
            color = Color.BLACK
            isAntiAlias = true
        }
        
        val path = android.graphics.Path().apply {
            moveTo(buttonX - buttonRadius * 0.3f, buttonY - buttonRadius * 0.5f)
            lineTo(buttonX - buttonRadius * 0.3f, buttonY + buttonRadius * 0.5f)
            lineTo(buttonX + buttonRadius * 0.4f, buttonY)
            close()
        }
        
        canvas.drawPath(path, trianglePaint)
        
        return bitmap
    }

    private fun generateSyntheticNativeAds() {
        repeat(SAMPLES_PER_CLASS / 4) {
            val width = 320
            val height = 280
            val bitmap = createSyntheticNativeAd(width, height)
            val sample = TrainingSample(
                image = bitmap,
                label = "native",
                boundingBox = android.graphics.RectF(0f, 0f, width.toFloat(), height.toFloat())
            )
            trainingSamples.add(sample)
        }
    }

    private fun createSyntheticNativeAd(width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        
        // White background
        canvas.drawColor(Color.WHITE)
        
        // Title text
        val titlePaint = android.graphics.Paint().apply {
            color = Color.BLACK
            textSize = 18f
            isAntiAlias = true
            isFakeBoldText = true
        }
        
        canvas.drawText("Sponsored Content", 20f, 40f, titlePaint)
        
        // Content text
        val contentPaint = android.graphics.Paint().apply {
            color = Color.parseColor("#757575")
            textSize = 14f
            isAntiAlias = true
        }
        
        val content = "Check out this amazing product! Limited time offer. Get yours today!"
        val lines = content.split(" ")
        var y = 80f
        
        lines.forEach { line ->
            canvas.drawText(line, 20f, y, contentPaint)
            y += 20f
        }
        
        // CTA button
        val buttonPaint = android.graphics.Paint().apply {
            color = Color.parseColor("#1E88E5")
            isAntiAlias = true
        }
        
        val buttonWidth = 120f
        val buttonHeight = 40f
        val buttonLeft = width - buttonWidth - 20f
        val buttonTop = height - buttonHeight - 20f
        
        canvas.drawRoundRect(
            buttonLeft,
            buttonTop,
            buttonLeft + buttonWidth,
            buttonTop + buttonHeight,
            6f, 6f,
            buttonPaint
        )
        
        val buttonTextPaint = android.graphics.Paint().apply {
            color = Color.WHITE
            textSize = 14f
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
        
        canvas.drawText(
            "Shop Now",
            buttonLeft + buttonWidth / 2f,
            buttonTop + buttonHeight / 2f + 5f,
            buttonTextPaint
        )
        
        return bitmap
    }

    private fun generateNegativeSamples() {
        repeat(SAMPLES_PER_CLASS) {
            val width = 300
            val height = 200
            val bitmap = createNegativeSample(width, height)
            val sample = TrainingSample(
                image = bitmap,
                label = "non_ad",
                boundingBox = android.graphics.RectF(0f, 0f, width.toFloat(), height.toFloat())
            )
            trainingSamples.add(sample)
        }
    }

    private fun createNegativeSample(width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        
        // Random background color
        val colors = listOf(
            Color.parseColor("#F5F5F5"),
            Color.parseColor("#FFFFFF"),
            Color.parseColor("#E8EAF6"),
            Color.parseColor("#FFF3E0")
        )
        
        canvas.drawColor(colors[Random.nextInt(colors.size)])
        
        // Add random UI elements (non-ad)
        val paint = android.graphics.Paint().apply {
            color = Color.parseColor("#333333")
            isAntiAlias = true
        }
        
        // Random text
        val texts = listOf("Settings", "Profile", "Home", "Search", "Menu")
        val text = texts[Random.nextInt(texts.size)]
        canvas.drawText(text, 20f, height / 2f, paint)
        
        return bitmap
    }

    private fun splitDataset() {
        val totalSize = trainingSamples.size
        val validationSize = (totalSize * VALIDATION_SPLIT).toInt()
        
        val shuffled = trainingSamples.shuffled()
        validationSamples.addAll(shuffled.take(validationSize))
        trainingSamples.clear()
        trainingSamples.addAll(shuffled.drop(validationSize))
    }

    private fun extractLabelFromFileName(fileName: String): String {
        return when {
            fileName.contains("banner") -> "banner"
            fileName.contains("video") -> "video"
            fileName.contains("native") -> "native"
            else -> "non_ad"
        }
    }

    private fun extractBoundingBoxFromFileName(fileName: String): android.graphics.RectF {
        // Extract bounding box from filename if available
        // Format: label_x_y_w_h.jpg
        val parts = fileName.removeSuffix(".jpg").removeSuffix(".png").split("_")
        return if (parts.size >= 5) {
            try {
                val x = parts[1].toFloat()
                val y = parts[2].toFloat()
                val w = parts[3].toFloat()
                val h = parts[4].toFloat()
                android.graphics.RectF(x, y, x + w, y + h)
            } catch (e: Exception) {
                android.graphics.RectF(0f, 0f, 300f, 250f)
            }
        } else {
            android.graphics.RectF(0f, 0f, 300f, 250f)
        }
    }

    /**
     * Get training statistics
     */
    fun getTrainingStats(): TrainingStats {
        return TrainingStats(
            totalSamples = trainingSamples.size + validationSamples.size,
            trainingSamples = trainingSamples.size,
            validationSamples = validationSamples.size,
            samplesPerClass = getSamplesPerClass()
        )
    }

    private fun getSamplesPerClass(): Map<String, Int> {
        val allSamples = trainingSamples + validationSamples
        return allSamples.groupBy { it.label }
            .mapValues { it.value.size }
    }

    /**
     * Export training data for external training
     */
    suspend fun exportTrainingData(outputDir: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val outputFolder = File(outputDir)
            if (!outputFolder.exists()) {
                outputFolder.mkdirs()
            }
            
            // Export training samples
            trainingSamples.forEachIndexed { index, sample ->
                val file = File(outputFolder, "train_${sample.label}_${index}.jpg")
                FileOutputStream(file).use { out ->
                    sample.image.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
            }
            
            // Export validation samples
            validationSamples.forEachIndexed { index, sample ->
                val file = File(outputFolder, "val_${sample.label}_${index}.jpg")
                FileOutputStream(file).use { out ->
                    sample.image.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
            }
            
            // Export labels file
            val labelsFile = File(outputFolder, "labels.txt")
            FileWriter(labelsFile).use { writer ->
                val labels = (trainingSamples + validationSamples)
                    .map { it.label }
                    .distinct()
                labels.forEach { label ->
                    writer.write("$label\n")
                }
            }
            
            Log.d(TAG, "Training data exported to $outputDir")
            true
            
        } catch (e: Exception) {
            Log.e(TAG, "Failed to export training data", e)
            false
        }
    }

    data class TrainingStats(
        val totalSamples: Int,
        val trainingSamples: Int,
        val validationSamples: Int,
        val samplesPerClass: Map<String, Int>
    )
}
