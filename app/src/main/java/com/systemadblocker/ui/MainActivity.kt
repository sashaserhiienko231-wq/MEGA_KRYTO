package com.systemadblocker.ui

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.lifecycleScope
import com.systemadblocker.R
import com.systemadblocker.databinding.ActivityMainBinding
import com.systemadblocker.ui.viewmodel.MainViewModel
import com.systemadblocker.utils.PreferencesManager
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        setupUI()
        observeViewModel()
        setupClickListeners()
        
        // Check initial state
        viewModel.checkInitialState()
    }

    private fun setupUI() {
        setSupportActionBar(binding.toolbar)
        
        // Set up toolbar
        supportActionBar?.apply {
            title = getString(R.string.main_title)
        }
        
        // Apply theme
        val nightMode = PreferencesManager(this).getThemePreference()
        AppCompatDelegate.setDefaultNightMode(nightMode)
    }

    private fun observeViewModel() {
        // Ad blocking state
        viewModel.isAdBlockingEnabled.observe(this) { enabled ->
            updateToggleState(enabled)
        }
        
        // Root access status
        viewModel.hasRootAccess.observe(this) { hasRoot ->
            updateRootStatus(hasRoot)
        }
        
        // Statistics
        viewModel.stats.observe(this) { stats ->
            updateStatistics(stats)
        }
        
        // Loading state
        viewModel.isLoading.observe(this) { loading ->
            updateLoadingState(loading)
        }
        
        // Messages
        viewModel.message.observe(this) { message ->
            if (message.isNotBlank()) {
                showSnackbar(message)
            }
        }
    }

    private fun setupClickListeners() {
        // Main toggle button
        binding.toggleButton.setOnClickListener {
            viewModel.toggleAdBlocking()
        }
        
        // Settings button
        binding.settingsButton.setOnClickListener {
            openSettings()
        }
        
        // Update button
        binding.updateButton.setOnClickListener {
            viewModel.updateBlocklists()
        }
        
        // Stats refresh
        binding.statsContainer.setOnClickListener {
            viewModel.refreshStats()
        }
        
        // Whitelist button
        binding.whitelistButton.setOnClickListener {
            openWhitelist()
        }
        
        // Blacklist button
        binding.blacklistButton.setOnClickListener {
            openBlacklist()
        }
    }

    private fun updateToggleState(enabled: Boolean) {
        binding.toggleButton.apply {
            text = if (enabled) {
                getString(R.string.toggle_enabled)
            } else {
                getString(R.string.toggle_disabled)
            }
            
            // Update button appearance
            if (enabled) {
                setBackgroundColor(getColor(R.color.status_active))
            } else {
                setBackgroundColor(getColor(R.color.status_inactive))
            }
        }
        
        // Update status text
        binding.statusText.text = if (enabled) {
            getString(R.string.status_active)
        } else {
            getString(R.string.status_inactive)
        }
    }

    private fun updateRootStatus(hasRoot: Boolean) {
        binding.rootStatus.apply {
            text = if (hasRoot) {
                getString(R.string.status_root_granted)
            } else {
                getString(R.string.status_root_denied)
            }
            
            setTextColor(
                getColor(
                    if (hasRoot) R.color.status_root_granted 
                    else R.color.status_root_denied
                )
            )
        }
        
        // Enable/disable controls based on root access
        binding.toggleButton.isEnabled = hasRoot
        binding.updateButton.isEnabled = hasRoot
    }

    private fun updateStatistics(stats: MainViewModel.StatsData) {
        binding.apply {
            adsBlockedCount.text = stats.adsBlocked.toString()
            domainsBlockedCount.text = stats.domainsBlocked.toString()
            requestsBlockedCount.text = stats.requestsBlocked.toString()
            lastUpdateTime.text = stats.lastUpdateText
            
            // Update progress indicators
            val progress = if (stats.totalDomains > 0) {
                (stats.domainsBlocked.toFloat() / stats.totalDomains * 100).toInt()
            } else 0
            
            progressIndicator.progress = progress
        }
    }

    private fun updateLoadingState(loading: Boolean) {
        binding.apply {
            progressBar.visibility = if (loading) android.view.View.VISIBLE else android.view.View.GONE
            toggleButton.isEnabled = !loading && viewModel.hasRootAccess.value == true
            updateButton.isEnabled = !loading && viewModel.hasRootAccess.value == true
        }
    }

    private fun showSnackbar(message: String) {
        androidx.appcompat.widget.AppCompatTextView(this).apply {
            text = message
            // TODO: Implement proper Snackbar
        }
    }

    private fun openSettings() {
        val intent = android.content.Intent(this, SettingsActivity::class.java)
        startActivity(intent)
    }

    private fun openWhitelist() {
        val intent = android.content.Intent(this, ListEditorActivity::class.java).apply {
            putExtra(ListEditorActivity.EXTRA_TYPE, ListEditorActivity.TYPE_WHITELIST)
        }
        startActivity(intent)
    }

    private fun openBlacklist() {
        val intent = android.content.Intent(this, ListEditorActivity::class.java).apply {
            putExtra(ListEditorActivity.EXTRA_TYPE, ListEditorActivity.TYPE_BLACKLIST)
        }
        startActivity(intent)
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_settings -> {
                openSettings()
                true
            }
            R.id.action_about -> {
                showAboutDialog()
                true
            }
            R.id.action_export -> {
                viewModel.exportSettings()
                true
            }
            R.id.action_import -> {
                viewModel.importSettings()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showAboutDialog() {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(getString(R.string.about_title))
            .setMessage(
                getString(R.string.about_description) + "\n\n" +
                getString(R.string.about_version, com.systemadblocker.BuildConfig.VERSION_NAME) + "\n" +
                getString(R.string.about_developer) + "\n" +
                getString(R.string.about_license)
            )
            .setPositiveButton(getString(R.string.dialog_ok), null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshStats()
    }

    override fun onDestroy() {
        super.onDestroy()
        // Cleanup if needed
    }
}
