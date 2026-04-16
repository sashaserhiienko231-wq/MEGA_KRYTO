package com.systemadblocker.ui.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.systemadblocker.ui.viewmodel.MainViewModel
import timber.log.Timber

/**
 * Settings Fragment
 */
class SettingsFragment : Fragment() {

    private lateinit var viewModel: MainViewModel

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return try {
            TextView(requireContext()).apply {
                text = "Settings"
                textSize = 18f
                setPadding(16, 16, 16, 16)
            }
        } catch (e: Exception) {
            Timber.e(e, "Error creating Settings fragment view")
            TextView(requireContext()).apply {
                text = "Settings Error"
                setPadding(16, 16, 16, 16)
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        try {
            viewModel = ViewModelProvider(requireActivity())[MainViewModel::class.java]
            setupUI()
            setupObservers()
            
        } catch (e: Exception) {
            Timber.e(e, "Error in Settings fragment onViewCreated")
        }
    }

    private fun setupUI() {
        try {
            // Setup settings UI
            view.setOnClickListener {
                toggleSafeMode()
            }
            
        } catch (e: Exception) {
            Timber.e(e, "Error setting up Settings UI")
        }
    }

    private fun setupObservers() {
        try {
            viewModel.safeModeEnabled.observe(viewLifecycleOwner) { enabled ->
                updateSafeModeStatus(enabled)
            }
            
            viewModel.errors.observe(viewLifecycleOwner) { error ->
                if (error.isNotEmpty()) {
                    showError(error)
                }
            }
            
        } catch (e: Exception) {
            Timber.e(e, "Error setting up Settings observers")
        }
    }

    private fun toggleSafeMode() {
        try {
            val currentlyEnabled = viewModel.safeModeEnabled.value == true
            if (currentlyEnabled) {
                viewModel.disableSafeMode()
            } else {
                viewModel.enableSafeMode()
            }
            
        } catch (e: Exception) {
            Timber.e(e, "Error toggling safe mode")
            viewModel.handleError("Safe mode toggle failed: ${e.message}")
        }
    }

    private fun updateSafeModeStatus(enabled: Boolean) {
        try {
            (view as? TextView)?.text = if (enabled) "Settings (Safe Mode)" else "Settings"
            
        } catch (e: Exception) {
            Timber.e(e, "Error updating safe mode status")
        }
    }

    private fun showError(error: String) {
        try {
            Timber.e("Settings Error: $error")
            
        } catch (e: Exception) {
            Timber.e(e, "Error showing settings error")
        }
    }
}
