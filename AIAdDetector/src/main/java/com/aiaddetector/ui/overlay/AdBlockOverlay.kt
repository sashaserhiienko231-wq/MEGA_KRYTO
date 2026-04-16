package com.aiaddetector.ui.overlay

import android.content.Context
import android.graphics.*
import android.view.*
import android.widget.*
import androidx.core.content.ContextCompat
import com.aiaddetector.R
import com.aiaddetector.data.AdBoundingBox
import timber.log.Timber
import kotlin.math.max
import kotlin.math.min

/**
 * Overlay view for blocking detected ads
 * Provides different blocking strategies based on ad type
 */
abstract class AdBlockOverlay protected constructor(
    protected val context: Context,
    protected val boundingBox: RectF
) {
    
    protected var view: View? = null
    protected var creationTime: Long = System.currentTimeMillis()
    protected var isExpired: Boolean = false
    
    abstract fun getView(): View
    abstract fun cleanup()
    
    fun getCreationTime(): Long = creationTime
    fun isExpired(): Boolean = isExpired
    
    companion object {
        private const val TAG = "AdBlockOverlay"
        private const val OVERLAY_ALPHA = 200
        private const val CORNER_RADIUS = 8f
        
        fun createBannerOverlay(
            context: Context,
            boundingBox: RectF,
            onBlock: () -> Unit
        ): AdBlockOverlay {
            return BannerAdOverlay(context, boundingBox, onBlock)
        }
        
        fun createVideoOverlay(
            context: Context,
            boundingBox: RectF,
            onSkip: () -> Unit,
            onMute: () -> Unit,
            onBlock: () -> Unit
        ): AdBlockOverlay {
            return VideoAdOverlay(context, boundingBox, onSkip, onMute, onBlock)
        }
        
        fun createNativeOverlay(
            context: Context,
            boundingBox: RectF,
            onBlock: () -> Unit
        ): AdBlockOverlay {
            return NativeAdOverlay(context, boundingBox, onBlock)
        }
        
        fun createGenericOverlay(
            context: Context,
            boundingBox: RectF,
            onBlock: () -> Unit
        ): AdBlockOverlay {
            return GenericAdOverlay(context, boundingBox, onBlock)
        }
    }
    
    /**
     * Banner ad overlay - hides with solid color
     */
    private class BannerAdOverlay(
        context: Context,
        boundingBox: RectF,
        private val onBlock: () -> Unit
    ) : AdBlockOverlay(context, boundingBox) {
        
        override fun getView(): View {
            return FrameLayout(context).apply {
                layoutParams = createLayoutParams()
                setBackgroundColor(ContextCompat.getColor(context, R.color.overlay_block))
                alpha = OVERLAY_ALPHA / 255f
                
                // Add blocked indicator
                addView(createBlockedIndicator())
                
                // Set click listener
                setOnClickListener {
                    onBlock()
                    isExpired = true
                }
                
                view = this
            }
        }
        
        override fun cleanup() {
            view = null
        }
        
        private fun createBlockedIndicator(): View {
            return TextView(context).apply {
                text = context.getString(R.string.ad_blocked)
                setTextColor(Color.WHITE)
                textSize = 12f
                setPadding(8, 4, 8, 4)
                setBackgroundColor(Color.parseColor("#FF0000"))
                
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.END or Gravity.TOP
                )
            }
        }
    }
    
    /**
     * Video ad overlay - provides skip and mute controls
     */
    private class VideoAdOverlay(
        context: Context,
        boundingBox: RectF,
        private val onSkip: () -> Unit,
        private val onMute: () -> Unit,
        private val onBlock: () -> Unit
    ) : AdBlockOverlay(context, boundingBox) {
        
        override fun getView(): View {
            val container = FrameLayout(context).apply {
                layoutParams = createLayoutParams()
                setBackgroundColor(Color.parseColor("#80000000"))
                alpha = OVERLAY_ALPHA / 255f
            }
            
            // Create control panel
            val controlPanel = createControlPanel()
            container.addView(controlPanel)
            
            view = container
            return container
        }
        
        override fun cleanup() {
            view = null
        }
        
        private fun createControlPanel(): View {
            val panel = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                setBackgroundColor(Color.parseColor("#CC000000"))
                setPadding(8, 8, 8, 8)
                
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                )
            }
            
            // Skip button
            val skipButton = createControlButton(
                text = "Skip",
                color = Color.parseColor("#4CAF50")
            ) {
                onSkip()
                isExpired = true
            }
            
            // Mute button
            val muteButton = createControlButton(
                text = "Mute",
                color = Color.parseColor("#FF9800")
            ) {
                onMute()
            }
            
            // Block button
            val blockButton = createControlButton(
                text = "Block",
                color = Color.parseColor("#F44336")
            ) {
                onBlock()
                isExpired = true
            }
            
            panel.addView(skipButton)
            panel.addView(muteButton)
            panel.addView(blockButton)
            
            return panel
        }
        
        private fun createControlButton(
            text: String,
            color: Int,
            onClick: () -> Unit
        ): Button {
            return Button(context).apply {
                this.text = text
                setBackgroundColor(color)
                setTextColor(Color.WHITE)
                textSize = 12f
                setPadding(16, 8, 16, 8)
                setOnClickListener { onClick() }
                
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(4, 0, 4, 0)
                }
            }
        }
    }
    
    /**
     * Native ad overlay - blurs the ad area
     */
    private class NativeAdOverlay(
        context: Context,
        boundingBox: RectF,
        private val onBlock: () -> Unit
    ) : AdBlockOverlay(context, boundingBox) {
        
        override fun getView(): View {
            return FrameLayout(context).apply {
                layoutParams = createLayoutParams()
                
                // Create blur effect using Paint
                val blurView = View(context).apply {
                    setBackgroundColor(Color.parseColor("#AAFFFFFF"))
                    setOnTouchListener { _, event ->
                        if (event.action == MotionEvent.ACTION_DOWN) {
                            onBlock()
                            isExpired = true
                            true
                        } else {
                            false
                        }
                    }
                }
                
                addView(blurView)
                view = this
            }
        }
        
        override fun cleanup() {
            view = null
        }
    }
    
    /**
     * Generic ad overlay - simple blocking overlay
     */
    private class GenericAdOverlay(
        context: Context,
        boundingBox: RectF,
        private val onBlock: () -> Unit
    ) : AdBlockOverlay(context, boundingBox) {
        
        override fun getView(): View {
            return FrameLayout(context).apply {
                layoutParams = createLayoutParams()
                setBackgroundColor(ContextCompat.getColor(context, R.color.overlay_block))
                alpha = OVERLAY_ALPHA / 255f
                
                // Add tap to remove
                setOnClickListener {
                    onBlock()
                    isExpired = true
                }
                
                view = this
            }
        }
        
        override fun cleanup() {
            view = null
        }
    }
    
    /**
     * Create layout parameters for overlay positioning
     */
    protected fun createLayoutParams(): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            boundingBox.width().toInt(),
            boundingBox.height().toInt(),
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            x = boundingBox.left.toInt()
            y = boundingBox.top.toInt()
        }
    }
    
    /**
     * Create rounded rectangle drawable
     */
    protected fun createRoundedRectDrawable(color: Int, cornerRadius: Float): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = cornerRadius
            shape = GradientDrawable.RECTANGLE
        }
    }
    
    /**
     * Apply rounded corners to a view
     */
    protected fun applyRoundedCorners(view: View, cornerRadius: Float) {
        view.background = createRoundedRectDrawable(
            ContextCompat.getColor(context, R.color.overlay_block),
            cornerRadius
        )
    }
}
