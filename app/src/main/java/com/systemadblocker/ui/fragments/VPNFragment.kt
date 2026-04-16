package com.systemadblocker.ui.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.systemadblocker.R
import com.systemadblocker.databinding.FragmentVpnBinding
import com.systemadblocker.ui.viewmodel.MainViewModel
import timber.log.Timber

/**
 * VPN Module Fragment
 */
class VPNFragment : Fragment() {

    private var _binding: FragmentVpnBinding? = null
    private val binding get() = _binding!!
    
    private lateinit var viewModel: MainViewModel

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        try {
            _binding = FragmentVpnBinding.inflate(inflater, container, false)
            return binding.root
        } catch (e: Exception) {
            Timber.e(e, "Error creating VPN fragment view")
            // Fallback to simple view
            return TextView(requireContext()).apply {
                text = "VPN Module Error"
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
            Timber.e(e, "Error in VPN fragment onViewCreated")
        }
    }

    private fun setupUI() {
        try {
            binding.toggleVpnButton.setOnClickListener {
                toggleVPN()
            }
            
            binding.updateVpnButton.setOnClickListener {
                updateVPN()
            }
            
        } catch (e: Exception) {
            Timber.e(e, "Error setting up VPN UI")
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
            Timber.e(e, "Error setting up VPN observers")
        }
    }

    private fun toggleVPN() {
        try {
            // Toggle VPN functionality
            Timber.d("VPN toggle clicked")
            
        } catch (e: Exception) {
            Timber.e(e, "Error toggling VPN")
            viewModel.handleError("VPN toggle failed: ${e.message}")
        }
    }

    private fun updateVPN() {
        try {
            // Update VPN configuration
            Timber.d("VPN update clicked")
            
        } catch (e: Exception) {
            Timber.e(e, "Error updating VPN")
            viewModel.handleError("VPN update failed: ${e.message}")
        }
    }

    private fun updateModuleStatus(status: Map<String, Boolean>) {
        try {
            val vpnEnabled = status["vpn"] == true
            binding.toggleVpnButton.isEnabled = vpnEnabled
            binding.vpnStatusText.text = if (vpnEnabled) "VPN Module Active" else "VPN Module Inactive"
            
        } catch (e: Exception) {
            Timber.e(e, "Error updating VPN module status")
        }
    }

    private fun showError(error: String) {
        try {
            binding.vpnErrorText.text = error
            binding.vpnErrorText.visibility = View.VISIBLE
            
        } catch (e: Exception) {
            Timber.e(e, "Error showing VPN error")
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
