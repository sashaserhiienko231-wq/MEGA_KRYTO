package com.systemadblocker.ui.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.systemadblocker.R
import com.systemadblocker.ui.viewmodel.MainViewModel
import timber.log.Timber

/**
 * AI Module Fragment
 */
class AIFragment : Fragment() {

    private lateinit var viewModel: MainViewModel

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return try {
            // Simple layout for AI module
            TextView(requireContext()).apply {
                text = "AI Ad Detection Module"
                textSize = 18f
                setPadding(16, 16, 16, 16)
            }
        } catch (e: Exception) {
            Timber.e(e, "Error creating AI fragment view")
            TextView(requireContext()).apply {
                text = "AI Module Error"
                setPadding(16, 16, 16, 16)
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        try {
            viewModel = ViewModelProvider(requireActivity())[MainViewModel::class.java]
            setupObservers()
            
        } catch (e: Exception) {
            Timber.e(e, "Error in AI fragment onViewCreated")
        }
    }

    private fun setupObservers() {
        try {
            viewModel.moduleStatus.observe(viewLifecycleOwner) { status ->
                updateModuleStatus(status)
            }
            
            viewModel.errors.observe(viewLifecycleOwner) { error ->
                if (error.isNotEmpty()) {
                    showError(error)
                }
            }
            
        } catch (e: Exception) {
            Timber.e(e, "Error setting up AI observers")
        }
    }

    private fun updateModuleStatus(status: Map<String, Boolean>) {
        try {
            val aiEnabled = status["ai"] == true
            (view as? TextView)?.text = if (aiEnabled) "AI Module Active" else "AI Module Inactive"
            
        } catch (e: Exception) {
            Timber.e(e, "Error updating AI module status")
        }
    }

    private fun showError(error: String) {
        try {
            Timber.e("AI Module Error: $error")
            
        } catch (e: Exception) {
            Timber.e(e, "Error showing AI error")
        }
    }
}
