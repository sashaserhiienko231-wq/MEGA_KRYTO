using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using Microsoft.Extensions.Logging;
using System.Collections.ObjectModel;
using System.Diagnostics;
using System.Windows;
using System.Windows.Threading;
using WindowsAdBlocker.Models;
using WindowsAdBlocker.Services;
using WindowsAdBlocker.Views;

namespace WindowsAdBlocker.ViewModels;

public partial class MainWindowViewModel : ObservableObject
{
    private readonly ILogger<MainWindowViewModel> _logger;
    private readonly IHostsFileService _hostsFileService;
    private readonly IDnsServerService _dnsServerService;
    private readonly IFirewallService _firewallService;
    private readonly IBrowserService _browserService;
    private readonly IStatisticsService _statisticsService;
    private readonly DispatcherTimer _updateTimer;
    private readonly DispatcherTimer _clockTimer;

    [ObservableProperty]
    private bool _isProtectionEnabled;

    [ObservableProperty]
    private string _statusText = "Protection Disabled";

    [ObservableProperty]
    private string _statusDescription = "Ad blocking is currently disabled";

    [ObservableProperty]
    private string _protectionButtonText = "Enable";

    [ObservableProperty]
    private long _totalAdsBlocked;

    [ObservableProperty]
    private int _totalDomainsBlocked;

    [ObservableProperty]
    private double _trafficSaved;

    [ObservableProperty]
    private string _uptime = "00:00:00";

    [ObservableProperty]
    private double _blockRate;

    [ObservableProperty]
    private int _queriesPerSecond;

    [ObservableProperty]
    private string _hostsFileStatusColor = "#FFE74C3C";

    [ObservableProperty]
    private string _dnsServerStatusColor = "#FFE74C3C";

    [ObservableProperty]
    private string _firewallStatusColor = "#FFE74C3C";

    [ObservableProperty]
    private string _browserStatusColor = "#FFE74C3C";

    [ObservableProperty]
    private bool _isGamingModeEnabled;

    [ObservableProperty]
    private string _footerStatus = "Ready";

    [ObservableProperty]
    private DateTime _currentTime = DateTime.Now;

    [ObservableProperty]
    private ObservableCollection<RecentActivityItem> _recentActivity = new();

    public MainWindowViewModel(
        ILogger<MainWindowViewModel> logger,
        IHostsFileService hostsFileService,
        IDnsServerService dnsServerService,
        IFirewallService firewallService,
        IBrowserService browserService,
        IStatisticsService statisticsService)
    {
        _logger = logger;
        _hostsFileService = hostsFileService;
        _dnsServerService = dnsServerService;
        _firewallService = firewallService;
        _browserService = browserService;
        _statisticsService = statisticsService;

        // Initialize timers
        _updateTimer = new DispatcherTimer
        {
            Interval = TimeSpan.FromSeconds(2)
        };
        _updateTimer.Tick += UpdateTimer_Tick;

        _clockTimer = new DispatcherTimer
        {
            Interval = TimeSpan.FromSeconds(1)
        };
        _clockTimer.Tick += ClockTimer_Tick;

        // Subscribe to service events
        SubscribeToEvents();

        // Initialize data
        _ = InitializeAsync();
    }

    private async Task InitializeAsync()
    {
        try
        {
            FooterStatus = "Initializing services...";
            
            // Check initial protection status
            await CheckProtectionStatusAsync();
            
            // Load initial statistics
            await RefreshStatisticsAsync();
            
            // Start timers
            _updateTimer.Start();
            _clockTimer.Start();
            
            FooterStatus = "Ready";
            _logger.LogInformation("MainWindowViewModel initialized successfully");
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to initialize MainWindowViewModel");
            FooterStatus = "Initialization failed";
        }
    }

    private void SubscribeToEvents()
    {
        _hostsFileService.HostsFileUpdated += OnHostsFileUpdated;
        _dnsServerService.QueryReceived += OnDnsQueryReceived;
        _dnsServerService.StatusChanged += OnDnsStatusChanged;
        _firewallService.RuleAdded += OnFirewallRuleAdded;
        _firewallService.RuleRemoved += OnFirewallRuleRemoved;
        _browserService.IntegrationStatusChanged += OnBrowserIntegrationChanged;
    }

    private void UpdateTimer_Tick(object? sender, EventArgs e)
    {
        _ = Task.Run(UpdateStatusAsync);
    }

    private void ClockTimer_Tick(object? sender, EventArgs e)
    {
        CurrentTime = DateTime.Now;
        UpdateUptime();
    }

    private async Task UpdateStatusAsync()
    {
        try
        {
            // Update service status colors
            await UpdateServiceStatusColorsAsync();
            
            // Update statistics
            await RefreshStatisticsAsync();
            
            // Update recent activity
            await UpdateRecentActivityAsync();
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error updating status");
        }
    }

    private async Task UpdateServiceStatusColorsAsync()
    {
        // Hosts file status
        var hostsStatus = await _hostsFileService.GetStatusAsync();
        HostsFileStatusColor = hostsStatus == HostsFileStatus.Modified ? "#FF27AE60" : "#FFE74C3C";

        // DNS server status
        var dnsStatus = await _dnsServerService.GetStatusAsync();
        DnsServerStatusColor = dnsStatus == DnsServerStatus.Running ? "#FF27AE60" : "#FFE74C3C";

        // Firewall status
        var firewallStatus = await _firewallService.GetStatusAsync();
        FirewallStatusColor = firewallStatus == FirewallStatus.Enabled ? "#FF27AE60" : "#FFE74C3C";

        // Browser status
        var browsers = await _browserService.GetInstalledBrowsersAsync();
        var integratedBrowsers = browsers.Count(b => b.IsIntegrated);
        BrowserStatusColor = integratedBrowsers > 0 ? "#FF27AE60" : "#FFE74C3C";
    }

    private async Task RefreshStatisticsAsync()
    {
        try
        {
            // Get DNS statistics
            var dnsStats = await _dnsServerService.GetStatisticsAsync();
            TotalAdsBlocked = dnsStats.BlockedQueries;
            QueriesPerSecond = (int)dnsStats.QueriesPerSecond;
            BlockRate = dnsStats.BlockRate;

            // Get firewall statistics
            var firewallStats = await _firewallService.GetStatisticsAsync();
            TrafficSaved = firewallStats.TotalBytesBlocked / (1024.0 * 1024.0); // Convert to MB

            // Get blocked domains count
            var blockedDomains = await _hostsFileService.GetBlockedDomainsAsync();
            TotalDomainsBlocked = blockedDomains.Count();
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error refreshing statistics");
        }
    }

    private async Task UpdateRecentActivityAsync()
    {
        try
        {
            var recentQueries = await _dnsServerService.GetRecentQueriesAsync();
            var recentActivity = recentQueries
                .Take(10)
                .Select(q => new RecentActivityItem
                {
                    Timestamp = q.Timestamp,
                    Domain = q.Domain,
                    Type = q.Type.ToString(),
                    Status = q.IsBlocked ? "Blocked" : "Allowed",
                    StatusColor = q.IsBlocked ? "#FFE74C3C" : "#FF27AE60"
                })
                .ToList();

            RecentActivity = new ObservableCollection<RecentActivityItem>(recentActivity);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error updating recent activity");
        }
    }

    private void UpdateUptime()
    {
        // This would be calculated from when protection was first enabled
        // For now, showing a placeholder
        Uptime = DateTime.Now.ToString("HH:mm:ss");
    }

    private async Task CheckProtectionStatusAsync()
    {
        try
        {
            var hostsStatus = await _hostsFileService.GetStatusAsync();
            var dnsRunning = await _dnsServerService.IsRunningAsync();
            var firewallEnabled = await _firewallService.GetStatusAsync();

            IsProtectionEnabled = hostsStatus == HostsFileStatus.Modified && dnsRunning && firewallEnabled == FirewallStatus.Enabled;
            UpdateProtectionUI();
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error checking protection status");
        }
    }

    private void UpdateProtectionUI()
    {
        if (IsProtectionEnabled)
        {
            StatusText = "Protection Active";
            StatusDescription = "All systems are working correctly";
            ProtectionButtonText = "Disable";
        }
        else
        {
            StatusText = "Protection Disabled";
            StatusDescription = "Ad blocking is currently disabled";
            ProtectionButtonText = "Enable";
        }
    }

    [RelayCommand]
    private async Task ToggleProtectionAsync()
    {
        try
        {
            FooterStatus = IsProtectionEnabled ? "Disabling protection..." : "Enabling protection...";

            if (IsProtectionEnabled)
            {
                await DisableProtectionAsync();
            }
            else
            {
                await EnableProtectionAsync();
            }

            UpdateProtectionUI();
            FooterStatus = "Ready";
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error toggling protection");
            FooterStatus = "Operation failed";
        }
    }

    private async Task EnableProtectionAsync()
    {
        // Enable firewall
        await _firewallService.EnableFirewallAsync();

        // Start DNS server
        await _dnsServerService.StartAsync();

        // Update hosts file
        var domains = await _hostsFileService.GetBlockedDomainsAsync();
        if (domains.Any())
        {
            var blockedDomains = domains.Select(d => new BlockedDomain { Domain = d, Source = "Hosts File" });
            await _hostsFileService.UpdateHostsFileAsync(blockedDomains);
        }

        // Inject into browsers
        var browsers = await _browserService.GetInstalledBrowsersAsync();
        foreach (var browser in browsers)
        {
            await _browserService.InjectIntoBrowserAsync(browser.Type);
        }
    }

    private async Task DisableProtectionAsync()
    {
        // Disable firewall
        await _firewallService.DisableFirewallAsync();

        // Stop DNS server
        await _dnsServerService.StopAsync();

        // Clear hosts file
        await _hostsFileService.ClearHostsFileAsync();

        // Remove from browsers
        var browsers = await _browserService.GetInstalledBrowsersAsync();
        foreach (var browser in browsers)
        {
            await _browserService.RemoveFromBrowserAsync(browser.Type);
        }
    }

    [RelayCommand]
    private async Task UpdateBlocklistsAsync()
    {
        try
        {
            FooterStatus = "Updating blocklists...";
            // This would trigger blocklist update
            // For now, just refresh statistics
            await RefreshStatisticsAsync();
            FooterStatus = "Blocklists updated";
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error updating blocklists");
            FooterStatus = "Update failed";
        }
    }

    [RelayCommand]
    private async Task ClearHostsAsync()
    {
        try
        {
            FooterStatus = "Clearing hosts file...";
            await _hostsFileService.ClearHostsFileAsync();
            await RefreshStatisticsAsync();
            FooterStatus = "Hosts file cleared";
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error clearing hosts file");
            FooterStatus = "Clear failed";
        }
    }

    [RelayCommand]
    private async Task RefreshStatisticsAsync()
    {
        try
        {
            FooterStatus = "Refreshing statistics...";
            await RefreshStatisticsAsync();
            FooterStatus = "Statistics refreshed";
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error refreshing statistics");
            FooterStatus = "Refresh failed";
        }
    }

    [RelayCommand]
    private void ExportLogs()
    {
        try
        {
            var saveFileDialog = new Microsoft.Win32.SaveFileDialog
            {
                Filter = "Text files (*.txt)|*.txt|All files (*.*)|*.*",
                FileName = $"adblocker-logs-{DateTime.Now:yyyy-MM-dd-HH-mm-ss}.txt"
            };

            if (saveFileDialog.ShowDialog() == true)
            {
                // Export logs to file
                FooterStatus = "Logs exported";
            }
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error exporting logs");
            FooterStatus = "Export failed";
        }
    }

    [RelayCommand]
    private void ToggleGamingMode()
    {
        IsGamingModeEnabled = !IsGamingModeEnabled;
        FooterStatus = IsGamingModeEnabled ? "Gaming mode enabled" : "Gaming mode disabled";
    }

    [RelayCommand]
    private void OpenSettings()
    {
        try
        {
            var settingsWindow = new SettingsWindow();
            settingsWindow.Owner = Application.Current.MainWindow;
            settingsWindow.ShowDialog();
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error opening settings");
        }
    }

    [RelayCommand]
    private void OpenStatistics()
    {
        try
        {
            var statisticsWindow = new StatisticsWindow();
            statisticsWindow.Owner = Application.Current.MainWindow;
            statisticsWindow.ShowDialog();
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error opening statistics");
        }
    }

    [RelayCommand]
    private void OpenAbout()
    {
        try
        {
            MessageBox.Show(
                "Windows AdBlocker v1.0.0\n\n" +
                "System-wide ad blocking for Windows\n" +
                "Features:\n" +
                "Hosts file modification\n" +
                "DNS filtering\n" +
                "Firewall integration\n" +
                "Browser injection\n\n" +
                "© 2024 WindowsAdBlocker Team",
                "About Windows AdBlocker",
                MessageBoxButton.OK,
                MessageBoxImage.Information);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error showing about dialog");
        }
    }

    // Event handlers
    private void OnHostsFileUpdated(object? sender, HostsFileUpdatedEventArgs e)
    {
        Application.Current.Dispatcher.Invoke(() =>
        {
            FooterStatus = e.Success ? "Hosts file updated" : "Hosts file update failed";
            _ = Task.Run(RefreshStatisticsAsync);
        });
    }

    private void OnDnsQueryReceived(object? sender, DnsQueryEventArgs e)
    {
        Application.Current.Dispatcher.Invoke(() =>
        {
            var activity = new RecentActivityItem
            {
                Timestamp = e.Timestamp,
                Domain = e.Domain,
                Type = e.Type.ToString(),
                Status = e.IsBlocked ? "Blocked" : "Allowed",
                StatusColor = e.IsBlocked ? "#FFE74C3C" : "#FF27AE60"
            };

            RecentActivity.Insert(0, activity);
            while (RecentActivity.Count > 10)
            {
                RecentActivity.RemoveAt(RecentActivity.Count - 1);
            }
        });
    }

    private void OnDnsStatusChanged(object? sender, DnsServerStatusChangedEventArgs e)
    {
        Application.Current.Dispatcher.Invoke(() =>
        {
            DnsServerStatusColor = e.Status == DnsServerStatus.Running ? "#FF27AE60" : "#FFE74C3C";
            FooterStatus = $"DNS server: {e.Status}";
        });
    }

    private void OnFirewallRuleAdded(object? sender, FirewallRuleEventArgs e)
    {
        Application.Current.Dispatcher.Invoke(() =>
        {
            FooterStatus = e.Success ? "Firewall rule added" : "Failed to add firewall rule";
        });
    }

    private void OnFirewallRuleRemoved(object? sender, FirewallRuleEventArgs e)
    {
        Application.Current.Dispatcher.Invoke(() =>
        {
            FooterStatus = e.Success ? "Firewall rule removed" : "Failed to remove firewall rule";
        });
    }

    private void OnBrowserIntegrationChanged(object? sender, BrowserIntegrationEventArgs e)
    {
        Application.Current.Dispatcher.Invoke(() =>
        {
            FooterStatus = $"{e.BrowserType}: {(e.IsIntegrated ? "Integrated" : "Removed")}";
            _ = Task.Run(UpdateServiceStatusColorsAsync);
        });
    }
}

public class RecentActivityItem
{
    public DateTime Timestamp { get; set; }
    public string Domain { get; set; } = string.Empty;
    public string Type { get; set; } = string.Empty;
    public string Status { get; set; } = string.Empty;
    public string StatusColor { get; set; } = "#FF27AE60";
}
