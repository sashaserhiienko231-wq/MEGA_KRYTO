package com.lsposed.adblocker.ui

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.recyclerview.widget.LinearLayoutManager
import com.lsposed.adblocker.R
import com.lsposed.adblocker.databinding.ActivityMainBinding
import com.lsposed.adblocker.ui.adapter.AppListAdapter
import com.lsposed.adblocker.ui.viewmodel.MainViewModel
import timber.log.Timber

/**
 * Main activity for the LSPosed AdBlocker module
 * Provides UI for managing ad blocking settings and viewing statistics
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by viewModels()
    private lateinit var appListAdapter: AppListAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        setupToolbar()
        setupRecyclerView()
        setupObservers()
        setupClickListeners()
        
        // Load installed apps
        viewModel.loadInstalledApps()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            title = getString(R.string.app_name)
            setDisplayHomeAsUpEnabled(false)
        }
    }

    private fun setupRecyclerView() {
        appListAdapter = AppListAdapter { appInfo ->
            viewModel.toggleAppBlocking(appInfo)
        }
        
        binding.recyclerViewApps.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = appListAdapter
            setHasFixedSize(true)
        }
    }

    private fun setupObservers() {
        viewModel.installedApps.observe(this) { apps ->
            appListAdapter.submitList(apps)
            binding.textViewEmpty.visibility = if (apps.isEmpty()) View.VISIBLE else View.GONE
        }
        
        viewModel.blockedAppsCount.observe(this) { count ->
            supportActionBar?.subtitle = getString(R.string.apps_blocked, count)
        }
        
        viewModel.totalAdsBlocked.observe(this) { count ->
            binding.textViewTotalAds.text = getString(R.string.total_ads_blocked, count)
        }
        
        viewModel.isLoading.observe(this) { isLoading ->
            binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        }
    }

    private fun setupClickListeners() {
        binding.fabRefresh.setOnClickListener {
            viewModel.refreshApps()
        }
        
        binding.buttonResetStats.setOnClickListener {
            viewModel.resetStatistics()
        }
        
        binding.buttonExportLogs.setOnClickListener {
            viewModel.exportLogs(this)
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        
        val searchItem = menu.findItem(R.id.action_search)
        val searchView = searchItem?.actionView as? SearchView
        
        searchView?.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                viewModel.filterApps(query ?: "")
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                viewModel.filterApps(newText ?: "")
                return true
            }
        })
        
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_settings -> {
                startActivity(Intent(this, SettingsActivity::class.java))
                true
            }
            R.id.action_about -> {
                showAboutDialog()
                true
            }
            R.id.action_enable_all -> {
                viewModel.enableAllApps()
                true
            }
            R.id.action_disable_all -> {
                viewModel.disableAllApps()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showAboutDialog() {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(R.string.about)
            .setMessage(getString(R.string.about_message))
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshStats()
    }
}
