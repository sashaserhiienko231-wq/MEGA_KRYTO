package com.systemadblocker.utils

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment

/**
 * Utility class for managing app permissions
 */
class PermissionManager(private val context: Context) {

    companion object {
        private const val TAG = "PermissionManager"
        
        // Permission request codes
        const val REQUEST_CODE_VPN = 1001
        const val REQUEST_CODE_OVERLAY = 1002
        const val REQUEST_CODE_ACCESSIBILITY = 1003
        const val REQUEST_CODE_NOTIFICATIONS = 1004
        const val REQUEST_CODE_WRITE_EXTERNAL_STORAGE = 1005
        const val REQUEST_CODE_FOREGROUND_SERVICE = 1006
    }

    /**
     * Get list of missing permissions
     */
    fun getMissingPermissions(): List<String> {
        val permissions = mutableListOf<String>()
        
        // Check VPN permission (handled differently)
        if (!hasVpnPermission()) {
            // VPN permission is granted through system dialog
        }
        
        // Check overlay permission
        if (!hasOverlayPermission()) {
            permissions.add("overlay")
        }
        
        // Check accessibility permission
        if (!hasAccessibilityPermission()) {
            permissions.add("accessibility")
        }
        
        // Check notification permission (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission()) {
            permissions.add("notification")
        }
        
        // Check write external storage
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q && !hasWriteExternalStoragePermission()) {
            permissions.add("write_external_storage")
        }
        
        return permissions
    }

    /**
     * Check if VPN permission is granted
     */
    fun hasVpnPermission(): Boolean {
        return try {
            // VPN permission is granted when user accepts the system dialog
            true // Placeholder - actual check would involve trying to prepare VPN
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Check if overlay permission is granted
     */
    fun hasOverlayPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            android.provider.Settings.canDrawOverlays(context)
        } else {
            true
        }
    }

    /**
     * Check if accessibility permission is granted
     */
    fun hasAccessibilityPermission(): Boolean {
        return try {
            val serviceId = "${context.packageName}/com.systemadblocker.service.AdAccessibilityService"
            val enabledServices = android.provider.Settings.Secure.getString(
                context.contentResolver,
                android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
            enabledServices?.contains(serviceId) == true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Check if notification permission is granted (Android 13+)
     */
    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * Check if write external storage permission is granted
     */
    fun hasWriteExternalStoragePermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Request permissions through appropriate dialogs
     */
    fun requestPermissions(permissions: List<String>, callback: (Boolean) -> Unit) {
        var allGranted = true
        
        permissions.forEach { permission ->
            when (permission) {
                "overlay" -> {
                    if (!hasOverlayPermission()) {
                        requestOverlayPermission()
                        allGranted = false
                    }
                }
                "accessibility" -> {
                    if (!hasAccessibilityPermission()) {
                        requestAccessibilityPermission()
                        allGranted = false
                    }
                }
                "notification" -> {
                    if (!hasNotificationPermission()) {
                        // Request through activity
                        allGranted = false
                    }
                }
                "write_external_storage" -> {
                    if (!hasWriteExternalStoragePermission()) {
                        // Request through activity
                        allGranted = false
                    }
                }
            }
        }
        
        callback(allGranted)
    }

    /**
     * Request overlay permission
     */
    private fun requestOverlayPermission() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val intent = Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                    data = android.net.Uri.parse("package:${context.packageName}")
                }
                context.startActivity(intent)
            }
        } catch (e: Exception) {
            // Handle error
        }
    }

    /**
     * Request accessibility permission
     */
    private fun requestAccessibilityPermission() {
        try {
            val intent = Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
            context.startActivity(intent)
        } catch (e: Exception) {
            // Handle error
        }
    }

    /**
     * Check if all critical permissions are granted
     */
    fun areAllPermissionsGranted(): Boolean {
        return getMissingPermissions().isEmpty()
    }

    /**
     * Get permission status for debugging
     */
    fun getPermissionStatus(): Map<String, Boolean> {
        return mapOf(
            "vpn" to hasVpnPermission(),
            "overlay" to hasOverlayPermission(),
            "accessibility" to hasAccessibilityPermission(),
            "notification" to hasNotificationPermission(),
            "write_external_storage" to hasWriteExternalStoragePermission()
        )
    }
}
