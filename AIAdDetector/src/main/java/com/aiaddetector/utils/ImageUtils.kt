package com.aiaddetector.utils

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.Image
import android.util.Log
import java.nio.ByteBuffer
import kotlin.math.min

/**
 * Utility class for image processing operations
 */
object ImageUtils {
    
    private const val TAG = "ImageUtils"
    
    /**
     * Convert Android Image to Bitmap
     */
    fun imageToBitmap(image: Image): Bitmap? {
        try {
            val planes = image.planes
            val buffer = planes[0].buffer
            val pixelStride = planes[0].pixelStride
            val rowStride = planes[0].rowStride
            val rowPadding = rowStride - pixelStride * image.width
            
            val bitmap = Bitmap.createBitmap(
                image.width + rowPadding / pixelStride,
                image.height,
                Bitmap.Config.ARGB_8888
            )
            
            bitmap.copyPixelsFromBuffer(buffer)
            
            // Crop if there's padding
            if (rowPadding == 0) {
                return bitmap
            } else {
                return Bitmap.createBitmap(bitmap, 0, 0, image.width, image.height)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error converting image to bitmap", e)
            return null
        }
    }
    
    /**
     * Resize bitmap to target dimensions while maintaining aspect ratio
     */
    fun resizeBitmap(bitmap: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
        val originalWidth = bitmap.width
        val originalHeight = bitmap.height
        
        val aspectRatio = originalWidth.toFloat() / originalHeight.toFloat()
        val targetAspectRatio = targetWidth.toFloat() / targetHeight.toFloat()
        
        val (newWidth, newHeight) = if (aspectRatio > targetAspectRatio) {
            Pair(targetWidth, (targetWidth / aspectRatio).toInt())
        } else {
            Pair((targetHeight * aspectRatio).toInt(), targetHeight)
        }
        
        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }
    
    /**
     * Center crop bitmap to target dimensions
     */
    fun centerCropBitmap(bitmap: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
        val originalWidth = bitmap.width
        val originalHeight = bitmap.height
        
        val scale = min(targetWidth.toFloat() / originalWidth, targetHeight.toFloat() / originalHeight)
        val scaledWidth = (originalWidth * scale).toInt()
        val scaledHeight = (originalHeight * scale).toInt()
        
        val scaledBitmap = Bitmap.createScaledBitmap(bitmap, scaledWidth, scaledHeight, true)
        
        val xOffset = (scaledWidth - targetWidth) / 2
        val yOffset = (scaledHeight - targetHeight) / 2
        
        return try {
            Bitmap.createBitmap(scaledBitmap, xOffset, yOffset, targetWidth, targetHeight)
        } catch (e: Exception) {
            Log.e(TAG, "Error cropping bitmap", e)
            scaledBitmap
        }
    }
    
    /**
     * Normalize bitmap for model input
     */
    fun normalizeBitmap(bitmap: Bitmap): ByteBuffer {
        val inputSize = 416 // YOLO input size
        val resizedBitmap = centerCropBitmap(bitmap, inputSize, inputSize)
        
        val byteBuffer = ByteBuffer.allocateDirect(4 * inputSize * inputSize * 3)
        byteBuffer.order(java.nio.ByteOrder.nativeOrder())
        
        val intValues = IntArray(inputSize * inputSize)
        resizedBitmap.getPixels(intValues, 0, resizedBitmap.width, 0, 0, resizedBitmap.width, resizedBitmap.height)
        
        var pixel = 0
        for (y in 0 until inputSize) {
            for (x in 0 until inputSize) {
                val value = intValues[pixel++]
                
                // Normalize to [0, 1] and convert to float
                byteBuffer.putFloat(((value shr 16) and 0xFF) / 255.0f) // R
                byteBuffer.putFloat(((value shr 8) and 0xFF) / 255.0f)  // G
                byteBuffer.putFloat((value and 0xFF) / 255.0f)         // B
            }
        }
        
        return byteBuffer
    }
    
    /**
     * Draw bounding box on bitmap
     */
    fun drawBoundingBox(bitmap: Bitmap, box: RectF, label: String, color: Int = Color.RED): Bitmap {
        val mutableBitmap = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(mutableBitmap)
        
        val paint = Paint().apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = this@drawBoundingBox.color
        }
        
        canvas.drawRect(box, paint)
        
        // Draw label
        val textPaint = Paint().apply {
            color = Color.WHITE
            textSize = 36f
            isFakeBoldText = true
        }
        
        val textBackgroundPaint = Paint().apply {
            color = this@drawBoundingBox.color
            style = Paint.Style.FILL
        }
        
        val textWidth = textPaint.measureText(label)
        val textHeight = textPaint.fontMetrics.let { it.bottom - it.top }
        
        val textBackground = RectF(
            box.left,
            box.top - textHeight - 8f,
            box.left + textWidth + 8f,
            box.top
        )
        
        canvas.drawRect(textBackground, textBackgroundPaint)
        canvas.drawText(label, box.left + 4f, box.top - 4f, textPaint)
        
        return mutableBitmap
    }
    
    /**
     * Calculate bitmap statistics
     */
    fun getBitmapStats(bitmap: Bitmap): Map<String, Any> {
        return mapOf(
            "width" to bitmap.width,
            "height" to bitmap.height,
            "config" to bitmap.config.toString(),
            "hasAlpha" to bitmap.hasAlpha(),
            "density" to bitmap.density,
            "byteCount" to bitmap.byteCount
        )
    }
}
