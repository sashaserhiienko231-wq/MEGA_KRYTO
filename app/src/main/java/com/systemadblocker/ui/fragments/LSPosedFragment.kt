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
 * LSPosed Module Fragment
 */
class LSPosedFragment : Fragment() {

    private lateinit var viewModel: MainViewModel

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return try {
            TextView(requireContext()).apply {
                text = "LSPosed Module"
                textSize = 18f
                setPadding(16, 16, 16, 16)
            }
        } catch (e: Exception) {
            Timber.e(e, "Error creating LSPosed fragment view")
            TextView(requireContext()).apply {
                text = "LSPosed Module Error"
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
            Timber.e(e, "Error in LSPosed fragment onViewCreated")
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
            Timber.e(e, "Error setting up LSPosed observers")
        }
    }

    private fun updateModuleStatus(status: Map<String, Boolean>) {
        try {
            val lsposedEnabled = status["lsposed"] == true
            (view as? TextView)?.text = if (lsposedEnabled) "LSPosed Module Active" else "LSPosed Module Inactive"
            
        } catch (e: Exception) {
            Timber.e(e, "Error updating LSPosed module status")
        }
    }

    private fun showError(error: String) {
        try {
            Timber.e("LSPosed Module Error: $error")
            
        } catch (e: Exception) {
            Timber.e(e, "Error showing LSPosed error")
        }
    }
}
