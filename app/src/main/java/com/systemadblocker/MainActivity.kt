package com.systemadblocker

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.systemadblocker.databinding.ActivityMainBinding
import com.systemadblocker.ui.viewmodel.MainViewModel
import com.systemadblocker.utils.PermissionManager
import com.systemadblocker.utils.CrashHandler
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Main activity for System AdBlocker - Unified control center
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by viewModels()
    private lateinit var permissionManager: PermissionManager

    companion object {
        private const val TAG = "MainActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        try {
            // Setup crash handler
            CrashHandler.initialize(this)
            
            // Initialize Timber logging
            if (BuildConfig.DEBUG) {
                Timber.plant(Timber.DebugTree())
            }
            
            // Initialize binding
            binding = ActivityMainBinding.inflate(layoutInflater)
            setContentView(binding.root)
            
            // Initialize permission manager
            permissionManager = PermissionManager(this)
            
            // Setup navigation
            setupNavigation()
            
            // Setup observers
            setupObservers()
            
            // Check permissions
            checkPermissions()
            
            Timber.d("MainActivity created successfully")
            
        } catch (e: Exception) {
            Timber.e(e, "Error in MainActivity onCreate")
            // Fallback to safe mode
            fallbackToSafeMode()
        }
    }

    private fun setupNavigation() {
        try {
            val navHostFragment = supportFragmentManager
                .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
            val navController = navHostFragment.navController
            
            binding.bottomNavigation.setupWithNavController(navController)
            
        } catch (e: Exception) {
            Timber.e(e, "Error setting up navigation")
        }
    }

    private fun setupObservers() {
        try {
            // Observe module status
            viewModel.moduleStatus.observe(this) { status ->
                updateModuleStatus(status)
            }
            
            // Observe errors
            viewModel.errors.observe(this) { error ->
                if (error.isNotEmpty()) {
                    showError(error)
                }
            }
            
        } catch (e: Exception) {
            Timber.e(e, "Error setting up observers")
        }
    }

    private fun checkPermissions() {
        lifecycleScope.launch {
            try {
                val missingPermissions = permissionManager.getMissingPermissions()
                
                if (missingPermissions.isNotEmpty()) {
                    Timber.w("Missing permissions: $missingPermissions")
                    requestPermissions(missingPermissions)
                } else {
                    Timber.d("All permissions granted")
                    initializeModules()
                }
                
            } catch (e: Exception) {
                Timber.e(e, "Error checking permissions")
            }
        }
    }

    private fun requestPermissions(permissions: List<String>) {
        try {
            // Request permissions through appropriate dialogs
            permissionManager.requestPermissions(permissions) { granted ->
                if (granted) {
                    initializeModules()
                } else {
                    showPermissionDeniedMessage()
                }
            }
            
        } catch (e: Exception) {
            Timber.e(e, "Error requesting permissions")
        }
    }

    private fun initializeModules() {
        lifecycleScope.launch {
            try {
                // Initialize VPN module
                viewModel.initializeVpnModule()
                
                // Initialize AI detection module
                viewModel.initializeAIModule()
                
                // Initialize LSPosed module
                viewModel.initializeLSPosedModule()
                
                // Initialize Root module
                viewModel.initializeRootModule()
                
                Timber.d("All modules initialized")
                
            } catch (e: Exception) {
                Timber.e(e, "Error initializing modules")
                viewModel.handleError("Module initialization failed: ${e.message}")
            }
        }
    }

    private fun updateModuleStatus(status: Map<String, Boolean>) {
        try {
            // Update UI based on module status
            binding.bottomNavigation.menu.findItem(R.id.vpn_fragment).isEnabled = status["vpn"] == true
            binding.bottomNavigation.menu.findItem(R.id.ai_fragment).isEnabled = status["ai"] == true
            binding.bottomNavigation.menu.findItem(R.id.lsposed_fragment).isEnabled = status["lsposed"] == true
            binding.bottomNavigation.menu.findItem(R.id.root_fragment).isEnabled = status["root"] == true
            
        } catch (e: Exception) {
            Timber.e(e, "Error updating module status")
        }
    }

    private fun showError(message: String) {
        try {
            // Show error to user
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Error")
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show()
            
        } catch (e: Exception) {
            Timber.e(e, "Error showing error dialog")
        }
    }

    private fun showPermissionDeniedMessage() {
        try {
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Permissions Required")
                .setMessage("This app requires certain permissions to function properly. Please grant them in settings.")
                .setPositiveButton("Settings") { _, _ ->
                    // Open app settings
                    val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = android.net.Uri.fromParts("package", packageName, null)
                    }
                    startActivity(intent)
                }
                .setNegativeButton("Cancel", null)
                .show()
            
        } catch (e: Exception) {
            Timber.e(e, "Error showing permission denied message")
        }
    }

    private fun fallbackToSafeMode() {
        try {
            // Disable all modules and show safe mode message
            viewModel.enableSafeMode()
            
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Safe Mode")
                .setMessage("The app encountered an error and has entered safe mode. Some features may be disabled.")
                .setPositiveButton("OK", null)
                .show()
            
        } catch (e: Exception) {
            Timber.e(e, "Error in fallback to safe mode")
        }
    }

    override fun onResume() {
        super.onResume()
        try {
            // Refresh module status
            viewModel.refreshModuleStatus()
        } catch (e: Exception) {
            Timber.e(e, "Error in onResume")
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            // Cleanup resources
            viewModel.cleanup()
        } catch (e: Exception) {
            Timber.e(e, "Error in onDestroy")
        }
    }
}
