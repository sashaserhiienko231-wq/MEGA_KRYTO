package com.lsposed.adblocker

import android.app.Application
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RelativeLayout
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Main LSPosed hook entry point
 * Implements runtime ad blocking through method interception and UI manipulation
 */
class MainHook : IXposedHookLoadPackage {

    companion object {
        private const val TAG = "AdBlockerHook"
        private val blockedAdsCount = AtomicLong(0)
        private val hookedPackages = ConcurrentHashMap<String, Boolean>()
        
        // Ad SDK patterns to hook
        private val AD_SDK_PATTERNS = mapOf(
            // Google AdMob
            "com.google.android.gms.ads" to listOf(
                "loadAd",
                "show",
                "showInterstitial",
                "showRewardedAd",
                "loadRewardedAd",
                "getAdSize",
                "getAdUnitId"
            ),
            // Facebook Audience Network
            "com.facebook.ads" to listOf(
                "loadAd",
                "show",
                "loadAdFromBid",
                "showWithActivity",
                "getAdSize"
            ),
            // Unity Ads
            "com.unity3d.ads" to listOf(
                "show",
                "load",
                "isReady",
                "getPlacementState"
            ),
            // AppLovin
            "com.applovin.adview" to listOf(
                "loadNextAd",
                "showAd",
                "getAdView"
            ),
            // AdColony
            "com.jirbo.adcolony" to listOf(
                "show",
                "playVideoAd",
                "showInterstitial"
            ),
            // Vungle
            "com.vungle.ads" to listOf(
                "playAd",
                "loadAd",
                "closeAd"
            ),
            // Chartboost
            "com.chartboost.sdk" to listOf(
                "showInterstitial",
                "showRewardedVideo",
                "cacheInterstitial"
            )
        )
        
        // Ad view patterns to detect
        private val AD_VIEW_PATTERNS = listOf(
            "ad", "banner", "sponsor", "promo", "advertisement",
            "ads_container", "ad_layout", "banner_container",
            "native_ad", "admob", "adsense", "doubleclick",
            "google_ads", "facebook_ads", "unity_ads"
        )
        
        // Suspicious view characteristics
        private val SUSPICIOUS_ASPECT_RATIOS = listOf(
            320f / 50f,   // Standard banner
            728f / 90f,   // Large banner
            300f / 250f,  // Medium rectangle
            468f / 60f,   // Full banner
            160f / 600f,  // Wide skyscraper
            250f / 250f,  // Square
            336f / 280f   // Large rectangle
        )
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        val packageName = lpparam.packageName
        
        // Skip system apps and our own module
        if (packageName.startsWith("android.") || 
            packageName.startsWith("com.android.") ||
            packageName.startsWith("com.google.android.") ||
            packageName == "com.lsposed.adblocker") {
            return
        }

        Timber.d("Loading package: $packageName")
        
        // Initialize hooks for this package
        initializeHooks(lpparam)
        
        // Mark as hooked
        hookedPackages[packageName] = true
    }

    private fun initializeHooks(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
            // Hook Application.onCreate for early initialization
            hookApplicationOnCreate(lpparam)
            
            // Hook ad SDK methods
            hookAdSDKs(lpparam)
            
            // Hook View creation for dynamic ad detection
            hookViewCreation(lpparam)
            
            // Hook layout inflation for ad detection
            hookLayoutInflater(lpparam)
            
            // Hook Activity lifecycle for UI scanning
            hookActivityLifecycle(lpparam)
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to initialize hooks for ${lpparam.packageName}")
        }
    }

    private fun hookApplicationOnCreate(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
            XposedHelpers.findAndHookMethod(
                Application::class.java,
                "onCreate",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val application = param.thisObject as Application
                        Timber.d("Application onCreate hooked: ${application.packageName}")
                        
                        // Initialize ad detection for this app
                        initializeAppContext(application)
                    }
                }
            )
        } catch (e: Exception) {
            Timber.e(e, "Failed to hook Application.onCreate")
        }
    }

    private fun hookAdSDKs(lpparam: XC_LoadPackage.LoadPackageParam) {
        AD_SDK_PATTERNS.forEach { (sdkPackage, methods) ->
            if (lpparam.packageName == sdkPackage || 
                lpparam.classLoader?.toString()?.contains(sdkPackage) == true) {
                
                methods.forEach { methodName ->
                    hookAdSDKMethod(lpparam, sdkPackage, methodName)
                }
            }
        }
    }

    private fun hookAdSDKMethod(lpparam: XC_LoadPackage.LoadPackageParam, sdkPackage: String, methodName: String) {
        try {
            // Hook common ad-related classes
            val adClasses = listOf(
                "AdView", "InterstitialAd", "RewardedAd", "NativeAd", 
                "AdLoader", "AdRequest", "MobileAds"
            )
            
            adClasses.forEach { className ->
                try {
                    val clazz = XposedHelpers.findClass(
                        "${sdkPackage}.${className}",
                        lpparam.classLoader
                    )
                    
                    XposedHelpers.findAndHookMethod(
                        clazz,
                        methodName,
                        object : XC_MethodHook() {
                            override fun beforeHookedMethod(param: MethodHookParam) {
                                Timber.d("Blocked ad method: $className.$methodName")
                                blockedAdsCount.incrementAndGet()
                                
                                // Block the ad by returning null or empty result
                                when (methodName) {
                                    "loadAd", "load", "loadNextAd", "loadAdFromBid" -> {
                                        param.result = null
                                    }
                                    "show", "showInterstitial", "showRewardedAd" -> {
                                        param.result = false
                                    }
                                    "getAdView" -> {
                                        param.result = null
                                    }
                                    "getAdSize" -> {
                                        param.result = null
                                    }
                                    else -> {
                                        param.result = null
                                    }
                                }
                            }
                        }
                    )
                    
                } catch (e: Exception) {
                    // Class might not exist, continue
                }
            }
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to hook $methodName in $sdkPackage")
        }
    }

    private fun hookViewCreation(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
            // Hook View constructor
            XposedHelpers.findAndHookConstructor(
                View::class.java,
                Context::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val view = param.thisObject as View
                        checkAndBlockAdView(view)
                    }
                }
            )
            
            // Hook ViewGroup.addView
            XposedHelpers.findAndHookMethod(
                ViewGroup::class.java,
                "addView",
                View::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val view = param.args[0] as View
                        if (shouldBlockView(view)) {
                            Timber.d("Blocking ad view addition")
                            param.result = null
                            blockedAdsCount.incrementAndGet()
                        }
                    }
                }
            )
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to hook View creation")
        }
    }

    private fun hookLayoutInflater(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
            val layoutInflaterClass = XposedHelpers.findClass(
                "com.android.internal.policy.PhoneLayoutInflater",
                lpparam.classLoader
            )
            
            XposedHelpers.findAndHookMethod(
                layoutInflaterClass,
                "createView",
                String::class.java,
                Context::class.java,
                android.util.AttributeSet::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val view = param.result as? View
                        view?.let { checkAndBlockAdView(it) }
                    }
                }
            )
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to hook LayoutInflater")
        }
    }

    private fun hookActivityLifecycle(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
            val activityClass = XposedHelpers.findClass(
                "android.app.Activity",
                lpparam.classLoader
            )
            
            // Hook onResume to scan for ads
            XposedHelpers.findAndHookMethod(
                activityClass,
                "onResume",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val activity = param.thisObject as android.app.Activity
                        scanAndBlockAds(activity)
                    }
                }
            )
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to hook Activity lifecycle")
        }
    }

    private fun checkAndBlockAdView(view: View) {
        if (shouldBlockView(view)) {
            try {
                // Hide the view
                view.visibility = View.GONE
                
                // Remove from parent if possible
                val parent = view.parent as? ViewGroup
                parent?.removeView(view)
                
                blockedAdsCount.incrementAndGet()
                Timber.d("Blocked ad view: ${view.javaClass.simpleName}")
                
            } catch (e: Exception) {
                Timber.e(e, "Failed to block ad view")
            }
        }
    }

    private fun shouldBlockView(view: View): Boolean {
        try {
            // Check view ID patterns
            val viewId = view.resources?.getResourceEntryName(view.id) ?: ""
            if (AD_VIEW_PATTERNS.any { pattern -> viewId.contains(pattern, ignoreCase = true) }) {
                return true
            }
            
            // Check class name patterns
            val className = view.javaClass.simpleName.lowercase()
            if (AD_VIEW_PATTERNS.any { pattern -> className.contains(pattern, ignoreCase = true) }) {
                return true
            }
            
            // Check content description
            val contentDesc = view.contentDescription?.toString() ?: ""
            if (AD_VIEW_PATTERNS.any { pattern -> contentDesc.contains(pattern, ignoreCase = true) }) {
                return true
            }
            
            // Check suspicious aspect ratios
            if (view.width > 0 && view.height > 0) {
                val aspectRatio = view.width.toFloat() / view.height.toFloat()
                if (SUSPICIOUS_ASPECT_RATIOS.any { Math.abs(it - aspectRatio) < 0.1f }) {
                    // Additional checks for suspicious views
                    if (isSuspiciousAdView(view)) {
                        return true
                    }
                }
            }
            
            // Check if it's a clickable overlay
            if (view.isClickable && isOverlayView(view)) {
                return true
            }
            
            return false
            
        } catch (e: Exception) {
            Timber.e(e, "Error checking view for ad patterns")
            return false
        }
    }

    private fun isSuspiciousAdView(view: View): Boolean {
        try {
            // Check if view is in common ad positions
            val layoutParams = view.layoutParams
            if (layoutParams is FrameLayout.LayoutParams) {
                // Bottom banner position
                if (layoutParams.gravity and android.view.Gravity.BOTTOM == android.view.Gravity.BOTTOM) {
                    return true
                }
            }
            
            // Check if view has ad-related tags
            val tag = view.tag?.toString() ?: ""
            if (AD_VIEW_PATTERNS.any { pattern -> tag.contains(pattern, ignoreCase = true) }) {
                return true
            }
            
            // Check if view loads from ad domains (WebView)
            if (view.javaClass.simpleName.contains("WebView", ignoreCase = true)) {
                return true
            }
            
            return false
            
        } catch (e: Exception) {
            return false
        }
    }

    private fun isOverlayView(view: View): Boolean {
        try {
            val layoutParams = view.layoutParams ?: return false
            
            // Check if view covers significant portion of screen
            if (view.width > 0 && view.height > 0) {
                val displayMetrics = view.resources.displayMetrics
                val screenWidth = displayMetrics.widthPixels
                val screenHeight = displayMetrics.heightPixels
                
                val coverageRatio = (view.width * view.height).toFloat() / (screenWidth * screenHeight)
                if (coverageRatio > 0.3f) { // Covers more than 30% of screen
                    return true
                }
            }
            
            return false
            
        } catch (e: Exception) {
            return false
        }
    }

    private fun scanAndBlockAds(activity: android.app.Activity) {
        try {
            // Scan the activity's view hierarchy for ads
            val rootView = activity.window.decorView
            scanViewHierarchy(rootView)
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to scan activity for ads")
        }
    }

    private fun scanViewHierarchy(view: View) {
        try {
            // Check current view
            checkAndBlockAdView(view)
            
            // Recursively check child views
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) {
                    val child = view.getChildAt(i)
                    if (child != null) {
                        scanViewHierarchy(child)
                    }
                }
            }
            
        } catch (e: Exception) {
            Timber.e(e, "Error scanning view hierarchy")
        }
    }

    private fun initializeAppContext(application: Application) {
        try {
            // Initialize any app-specific ad blocking logic
            Timber.d("Initialized ad blocking for ${application.packageName}")
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to initialize app context")
        }
    }

    fun getBlockedAdsCount(): Long = blockedAdsCount.get()
    
    fun getHookedPackages(): Set<String> = hookedPackages.keys.toSet()
    
    fun resetStats() {
        blockedAdsCount.set(0)
        hookedPackages.clear()
    }
}
