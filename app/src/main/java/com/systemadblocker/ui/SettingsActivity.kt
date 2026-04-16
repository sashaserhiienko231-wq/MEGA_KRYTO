package com.systemadblocker.ui

import android.os.Bundle
import android.view.MenuItem
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import com.systemadblocker.R
import com.systemadblocker.databinding.ActivitySettingsBinding
import com.systemadblocker.ui.viewmodel.SettingsViewModel
import org.koin.androidx.viewmodel.ext.android.viewModel

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private val viewModel: SettingsViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        setupUI()
        observeViewModel()
        
        if (savedInstanceState == null) {
            supportFragmentManager
                .beginTransaction()
                .replace(R.id.settings_container, SettingsFragment())
                .commit()
        }
    }

    private fun setupUI() {
        setSupportActionBar(binding.toolbar)
        
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
            title = getString(R.string.settings_title)
        }
    }

    private fun observeViewModel() {
        viewModel.message.observe(this) { message ->
            if (message.isNotBlank()) {
                showSnackbar(message)
            }
        }
    }

    private fun showSnackbar(message: String) {
        androidx.appcompat.widget.AppCompatTextView(this).apply {
            text = message
            // TODO: Implement proper Snackbar
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                finish()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    class SettingsFragment : PreferenceFragmentCompat() {
        
        private val viewModel: SettingsViewModel by viewModel()

        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.preferences, rootKey)
            
            setupPreferences()
            observeViewModel()
        }

        private fun setupPreferences() {
            // Blocklist preferences
            findPreference<SwitchPreferenceCompat>("oisd_enabled")?.setOnPreferenceChangeListener { _, newValue ->
                viewModel.toggleBlocklist("oisd", newValue as Boolean)
                true
            }
            
            findPreference<SwitchPreferenceCompat>("stevenblack_enabled")?.setOnPreferenceChangeListener { _, newValue ->
                viewModel.toggleBlocklist("stevenblack", newValue as Boolean)
                true
            }
            
            findPreference<SwitchPreferenceCompat>("adaway_enabled")?.setOnPreferenceChangeListener { _, newValue ->
                viewModel.toggleBlocklist("adaway", newValue as Boolean)
                true
            }
            
            findPreference<SwitchPreferenceCompat>("custom_enabled")?.setOnPreferenceChangeListener { _, newValue ->
                viewModel.toggleBlocklist("custom", newValue as Boolean)
                true
            }
            
            // DNS preferences
            findPreference<SwitchPreferenceCompat>("dns_override_enabled")?.setOnPreferenceChangeListener { _, newValue ->
                viewModel.toggleDnsOverride(newValue as Boolean)
                true
            }
            
            findPreference<Preference>("dns_server")?.setOnPreferenceClickListener {
                showDnsServerDialog()
                true
            }
            
            // YouTube preferences
            findPreference<SwitchPreferenceCompat>("youtube_ads_enabled")?.setOnPreferenceChangeListener { _, newValue ->
                viewModel.toggleYouTubeAds(newValue as Boolean)
                true
            }
            
            findPreference<SwitchPreferenceCompat>("youtube_suggestions_enabled")?.setOnPreferenceChangeListener { _, newValue ->
                viewModel.toggleYouTubeSuggestions(newValue as Boolean)
                true
            }
            
            findPreference<SwitchPreferenceCompat>("youtube_comments_enabled")?.setOnPreferenceChangeListener { _, newValue ->
                viewModel.toggleYouTubeComments(newValue as Boolean)
                true
            }
            
            // Update preferences
            findPreference<Preference>("update_frequency")?.setOnPreferenceClickListener {
                showUpdateFrequencyDialog()
                true
            }
            
            findPreference<Preference>("update_now")?.setOnPreferenceClickListener {
                viewModel.updateBlocklists()
                true
            }
            
            // Firewall preferences
            findPreference<SwitchPreferenceCompat>("firewall_enabled")?.setOnPreferenceChangeListener { _, newValue ->
                viewModel.toggleFirewall(newValue as Boolean)
                true
            }
            
            findPreference<Preference>("app_firewall")?.setOnPreferenceClickListener {
                openAppFirewall()
                true
            }
        }

        private fun observeViewModel() {
            viewModel.message.observe(this) { message ->
                if (message.isNotBlank()) {
                    showSnackbar(message)
                }
            }
        }

        private fun showDnsServerDialog() {
            val options = arrayOf(
                "System DNS",
                "AdGuard DNS",
                "Cloudflare Family",
                "Custom DNS"
            )
            
            androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle("Select DNS Server")
                .setItems(options) { _, which ->
                    val server = when (which) {
                        0 -> "system"
                        1 -> "adguard"
                        2 -> "cloudflare_family"
                        3 -> "custom"
                        else -> "system"
                    }
                    viewModel.setDnsServer(server)
                }
                .show()
        }

        private fun showUpdateFrequencyDialog() {
            val options = arrayOf(
                "Manual Only",
                "Daily",
                "Weekly",
                "Monthly"
            )
            
            androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle("Update Frequency")
                .setItems(options) { _, which ->
                    val frequency = when (which) {
                        0 -> "manual"
                        1 -> "daily"
                        2 -> "weekly"
                        3 -> "monthly"
                        else -> "weekly"
                    }
                    viewModel.setUpdateFrequency(frequency)
                }
                .show()
        }

        private fun openAppFirewall() {
            val intent = android.content.Intent(requireContext(), AppFirewallActivity::class.java)
            startActivity(intent)
        }

        private fun showSnackbar(message: String) {
            androidx.appcompat.widget.AppCompatTextView(requireContext()).apply {
                text = message
                // TODO: Implement proper Snackbar
            }
        }
    }
}
