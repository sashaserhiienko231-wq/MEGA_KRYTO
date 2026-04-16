package com.aiaddetector.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.Display
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.aiaddetector.R
import com.aiaddetector.data.DetectionResult
import com.aiaddetector.utils.ImageUtils
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.nio.ByteBuffer

/**
 * Service responsible for capturing screen content for AI analysis
 * Uses MediaProjection API for efficient screen capture
 */
class ScreenCaptureService : Service() {

    companion object {
        private const val TAG = "ScreenCaptureService"
        private const val NOTIFICATION_ID = 1001
        private const val VIRTUAL_DISPLAY_NAME = "AIAdDetector"
        
        // Screen capture settings
        private const val CAPTURE_FPS = 15
        private const val CAPTURE_BUFFER_SIZE = 3
        private const val MAX_CAPTURE_WIDTH = 1080
        private const val MAX_CAPTURE_HEIGHT = 1920
        
        // Singleton instance for global access
        @Volatile
        private var INSTANCE: ScreenCaptureService? = null
        
        fun getInstance(): ScreenCaptureService? = INSTANCE
        
        // Screen frame flow for other components
        private val _screenFrameFlow = MutableSharedFlow<Bitmap>(
            replay = 0,
            extraBufferCapacity = 1
        )
        val screenFrameFlow: SharedFlow<Bitmap> = _screenFrameFlow.asSharedFlow()
    }

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var handler: Handler? = null
    private var displayMetrics: DisplayMetrics? = null
    private var isCapturing = false
    
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var captureJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        INSTANCE = this
        
        handler = Handler(Looper.getMainLooper())
        displayMetrics = DisplayMetrics()
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val displayManager = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
            val display = displayManager.getDisplay(Display.DEFAULT_DISPLAY)
            display?.getRealMetrics(displayMetrics)
        } else {
            @Suppress("DEPRECATION")
            val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            windowManager.defaultDisplay.getMetrics(displayMetrics)
        }
        
        Log.d(TAG, "ScreenCaptureService created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_CAPTURE -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
                val data = intent.getParcelableExtra<Intent>(EXTRA_DATA)
                startScreenCapture(resultCode, data)
            }
            ACTION_STOP_CAPTURE -> {
                stopScreenCapture()
            }
            else -> {
                Log.w(TAG, "Unknown action: ${intent?.action}")
            }
        }
        
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startScreenCapture(resultCode: Int, data: Intent?) {
        if (isCapturing) {
            Log.d(TAG, "Screen capture already running")
            return
        }

        try {
            val mediaProjectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            mediaProjection = mediaProjectionManager.getMediaProjection(resultCode, data!!)
            
            if (mediaProjection == null) {
                Log.e(TAG, "Failed to get MediaProjection")
                stopSelf()
                return
            }

            setupImageReader()
            createVirtualDisplay()
            startForegroundService()
            startCaptureLoop()
            
            isCapturing = true
            Log.d(TAG, "Screen capture started successfully")
            
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start screen capture", e)
            stopSelf()
        }
    }

    private fun setupImageReader() {
        val width = minOf(displayMetrics?.widthPixels ?: 1080, MAX_CAPTURE_WIDTH)
        val height = minOf(displayMetrics?.heightPixels ?: 1920, MAX_CAPTURE_HEIGHT)
        
        imageReader = ImageReader.newInstance(
            width,
            height,
            PixelFormat.RGBA_8888,
            CAPTURE_BUFFER_SIZE
        )
        
        imageReader?.setOnImageAvailableListener({ reader ->
            val image = reader.acquireLatestImage()
            if (image != null) {
                processImage(image)
                image.close()
            }
        }, handler)
    }

    private fun createVirtualDisplay() {
        val width = minOf(displayMetrics?.widthPixels ?: 1080, MAX_CAPTURE_WIDTH)
        val height = minOf(displayMetrics?.heightPixels ?: 1920, MAX_CAPTURE_HEIGHT)
        val density = displayMetrics?.densityDpi ?: DisplayMetrics.DENSITY_DEFAULT
        
        virtualDisplay = mediaProjection?.createVirtualDisplay(
            VIRTUAL_DISPLAY_NAME,
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface,
            null,
            null
        )
        
        Log.d(TAG, "Virtual display created: ${width}x${height} @${density}dpi")
    }

    private fun startCaptureLoop() {
        captureJob = serviceScope.launch {
            while (isActive && isCapturing) {
                try {
                    // Trigger image capture
                    imageReader?.acquireLatestImage()?.let { image ->
                        processImage(image)
                        image.close()
                    }
                    
                    delay(1000L / CAPTURE_FPS) // Control capture rate
                    
                } catch (e: Exception) {
                    Log.e(TAG, "Error in capture loop", e)
                    delay(100) // Brief pause on error
                }
            }
        }
    }

    private fun processImage(image: Image) {
        try {
            val bitmap = ImageUtils.imageToBitmap(image)
            bitmap?.let { 
                // Publish to flow for AI processing
                _screenFrameFlow.tryEmit(it)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error processing image", e)
        }
    }

    private fun startForegroundService() {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.screen_capture_service))
            .setContentText(getString(R.string.ai_detection_active))
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
        
        startForeground(NOTIFICATION_ID, notification)
    }

    private fun stopScreenCapture() {
        if (!isCapturing) return
        
        try {
            captureJob?.cancel()
            virtualDisplay?.release()
            imageReader?.close()
            mediaProjection?.stop()
            
            isCapturing = false
            Log.d(TAG, "Screen capture stopped")
            
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping screen capture", e)
        } finally {
            stopForeground(true)
            stopSelf()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopScreenCapture()
        serviceScope.cancel()
        INSTANCE = null
        Log.d(TAG, "ScreenCaptureService destroyed")
    }

    /**
     * Get current screen capture status
     */
    fun isCapturing(): Boolean = isCapturing

    /**
     * Get screen dimensions
     */
    fun getScreenDimensions(): Pair<Int, Int> {
        return Pair(
            displayMetrics?.widthPixels ?: 1080,
            displayMetrics?.heightPixels ?: 1920
        )
    }

    /**
     * Get screen density
     */
    fun getScreenDensity(): Float {
        return displayMetrics?.density ?: 2.0f
    }

    companion object {
        const val ACTION_START_CAPTURE = "com.aiaddetector.START_CAPTURE"
        const val ACTION_STOP_CAPTURE = "com.aiaddetector.STOP_CAPTURE"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "data"
        const val CHANNEL_ID = "screen_capture_channel"
    }
}
