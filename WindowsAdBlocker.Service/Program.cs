using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Hosting;
using Microsoft.Extensions.Logging;
using Microsoft.Extensions.Configuration;
using Serilog;
using System.Diagnostics;
using System.IO;
using System.ServiceProcess;
using WindowsAdBlocker.Services;

namespace WindowsAdBlocker.Service;

public class Program
{
    public static void Main(string[] args)
    {
        // Configure Serilog
        Log.Logger = new LoggerConfiguration()
            .MinimumLevel.Information()
            .WriteTo.File("logs/adblocker-service-.txt", rollingInterval: RollingInterval.Day)
            .WriteTo.EventLog("Windows AdBlocker Service", manageEventSource: true)
            .WriteTo.Debug()
            .CreateLogger();

        try
        {
            Log.Information("Starting Windows AdBlocker Service");

            var builder = Host.CreateDefaultBuilder(args)
                .UseWindowsService()
                .UseSerilog()
                .ConfigureServices((context, services) =>
                {
                    ConfigureServices(services, context.Configuration);
                });

            var host = builder.Build();
            host.Run();
        }
        catch (Exception ex)
        {
            Log.Fatal(ex, "Service failed to start");
            throw;
        }
        finally
        {
            Log.CloseAndFlush();
        }
    }

    private static void ConfigureServices(IServiceCollection services, IConfiguration configuration)
    {
        // Configuration
        services.AddSingleton(configuration);

        // Core services
        services.AddSingleton<IHostsFileService, HostsFileService>();
        services.AddSingleton<IDnsServerService, DnsServerService>();
        services.AddSingleton<IFirewallService, FirewallService>();
        services.AddSingleton<IBrowserService, BrowserService>();
        services.AddSingleton<IBlocklistService, BlocklistService>();
        services.AddSingleton<IStatisticsService, StatisticsService>();

        // Service management
        services.AddHostedService<AdBlockerBackgroundService>();
        services.AddHostedService<BlocklistUpdateService>();
        services.AddHostedService<StatisticsCollectionService>();
    }
}

public class AdBlockerBackgroundService : BackgroundService
{
    private readonly ILogger<AdBlockerBackgroundService> _logger;
    private readonly IHostsFileService _hostsFileService;
    private readonly IDnsServerService _dnsServerService;
    private readonly IFirewallService _firewallService;
    private readonly IBrowserService _browserService;
    private readonly IConfiguration _configuration;

    public AdBlockerBackgroundService(
        ILogger<AdBlockerBackgroundService> logger,
        IHostsFileService hostsFileService,
        IDnsServerService dnsServerService,
        IFirewallService firewallService,
        IBrowserService browserService,
        IConfiguration configuration)
    {
        _logger = logger;
        _hostsFileService = hostsFileService;
        _dnsServerService = dnsServerService;
        _firewallService = firewallService;
        _browserService = browserService;
        _configuration = configuration;
    }

    protected override async Task ExecuteAsync(CancellationToken stoppingToken)
    {
        _logger.LogInformation("AdBlocker Background Service starting");

        try
        {
            // Initialize all services
            await InitializeServicesAsync();

            // Start main services
            await StartServicesAsync();

            // Keep the service running
            while (!stoppingToken.IsCancellationRequested)
            {
                await Task.Delay(TimeSpan.FromMinutes(1), stoppingToken);
                
                // Perform periodic health checks
                await PerformHealthChecksAsync();
            }
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error in background service");
        }
        finally
        {
            await StopServicesAsync();
            _logger.LogInformation("AdBlocker Background Service stopped");
        }
    }

    private async Task InitializeServicesAsync()
    {
        _logger.LogInformation("Initializing services");

        // Initialize hosts file service
        await _hostsFileService.BackupHostsFileAsync();

        // Initialize firewall service
        await _firewallService.InitializeAsync();

        // Initialize browser service
        await _browserService.InitializeAsync();

        _logger.LogInformation("All services initialized");
    }

    private async Task StartServicesAsync()
    {
        _logger.LogInformation("Starting core services");

        // Start DNS server if enabled
        var dnsEnabled = _configuration.GetValue<bool>("AdBlocker:DnsServer:Enabled", true);
        if (dnsEnabled)
        {
            await _dnsServerService.StartAsync();
            _logger.LogInformation("DNS server started");
        }

        // Enable firewall if enabled
        var firewallEnabled = _configuration.GetValue<bool>("AdBlocker:Firewall:Enabled", true);
        if (firewallEnabled)
        {
            await _firewallService.EnableFirewallAsync();
            _logger.LogInformation("Firewall enabled");
        }

        // Inject into browsers if enabled
        var browsers = await _browserService.GetInstalledBrowsersAsync();
        foreach (var browser in browsers)
        {
            var browserEnabled = _configuration.GetValue<bool>($"AdBlocker:Browser:{browser.Type}:Enabled", true);
            if (browserEnabled && !browser.IsIntegrated)
            {
                await _browserService.InjectIntoBrowserAsync(browser.Type);
                _logger.LogInformation("Injected into {Browser}", browser.Name);
            }
        }

        _logger.LogInformation("All core services started");
    }

    private async Task StopServicesAsync()
    {
        _logger.LogInformation("Stopping services");

        // Stop DNS server
        await _dnsServerService.StopAsync();

        // Disable firewall
        await _firewallService.DisableFirewallAsync();

        // Remove from browsers
        var browsers = await _browserService.GetInstalledBrowsersAsync();
        foreach (var browser in browsers)
        {
            if (browser.IsIntegrated)
            {
                await _browserService.RemoveFromBrowserAsync(browser.Type);
            }
        }

        _logger.LogInformation("All services stopped");
    }

    private async Task PerformHealthChecksAsync()
    {
        try
        {
            // Check DNS server status
            var dnsRunning = await _dnsServerService.IsRunningAsync();
            if (!dnsRunning)
            {
                _logger.LogWarning("DNS server is not running, attempting to restart");
                await _dnsServerService.StartAsync();
            }

            // Check firewall status
            var firewallStatus = await _firewallService.GetStatusAsync();
            if (firewallStatus == FirewallStatus.Error)
            {
                _logger.LogWarning("Firewall is in error state, attempting to reinitialize");
                await _firewallService.InitializeAsync();
            }

            // Check browser integration status
            var browsers = await _browserService.GetInstalledBrowsersAsync();
            foreach (var browser in browsers)
            {
                var browserEnabled = _configuration.GetValue<bool>($"AdBlocker:Browser:{browser.Type}:Enabled", true);
                if (browserEnabled && browser.IsRunning && !browser.IsIntegrated)
                {
                    _logger.LogInformation("Browser {Browser} is running but not integrated, injecting", browser.Name);
                    await _browserService.InjectIntoBrowserAsync(browser.Type);
                }
            }
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error during health check");
        }
    }
}

public class BlocklistUpdateService : BackgroundService
{
    private readonly ILogger<BlocklistUpdateService> _logger;
    private readonly IBlocklistService _blocklistService;
    private readonly IHostsFileService _hostsFileService;
    private readonly IDnsServerService _dnsServerService;
    private readonly IBrowserService _browserService;
    private readonly IConfiguration _configuration;

    public BlocklistUpdateService(
        ILogger<BlocklistUpdateService> logger,
        IBlocklistService blocklistService,
        IHostsFileService hostsFileService,
        IDnsServerService dnsServerService,
        IBrowserService browserService,
        IConfiguration configuration)
    {
        _logger = logger;
        _blocklistService = blocklistService;
        _hostsFileService = hostsFileService;
        _dnsServerService = dnsServerService;
        _browserService = browserService;
        _configuration = configuration;
    }

    protected override async Task ExecuteAsync(CancellationToken stoppingToken)
    {
        var updateInterval = TimeSpan.Parse(_configuration["AdBlocker:Blocklists:UpdateInterval"] ?? "01:00:00");
        
        _logger.LogInformation("Blocklist Update Service starting with interval {Interval}", updateInterval);

        // Perform initial update
        await UpdateBlocklistsAsync();

        // Schedule periodic updates
        using var timer = new PeriodicTimer(updateInterval);
        
        try
        {
            while (await timer.WaitForNextTickAsync(stoppingToken))
            {
                await UpdateBlocklistsAsync();
            }
        }
        catch (OperationCanceledException)
        {
            _logger.LogInformation("Blocklist Update Service stopping");
        }
    }

    private async Task UpdateBlocklistsAsync()
    {
        try
        {
            _logger.LogInformation("Starting blocklist update");

            // Download latest blocklists
            var domains = await _blocklistService.UpdateBlocklistsAsync();
            
            if (domains.Any())
            {
                // Update hosts file
                await _hostsFileService.UpdateHostsFileAsync(domains);
                
                // Update DNS server blocklist
                await _dnsServerService.UpdateBlocklistAsync(domains);
                
                // Update browser filters
                var browsers = await _browserService.GetInstalledBrowsersAsync();
                foreach (var browser in browsers.Where(b => b.IsIntegrated))
                {
                    var filters = await _blocklistService.GetBrowserFiltersAsync();
                    await _browserService.UpdateFiltersAsync(browser.Type, filters);
                }
                
                _logger.LogInformation("Blocklist update completed with {Count} domains", domains.Count());
            }
            else
            {
                _logger.LogWarning("No domains found in blocklist update");
            }
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error during blocklist update");
        }
    }
}

public class StatisticsCollectionService : BackgroundService
{
    private readonly ILogger<StatisticsCollectionService> _logger;
    private readonly IStatisticsService _statisticsService;
    private readonly IHostsFileService _hostsFileService;
    private readonly IDnsServerService _dnsServerService;
    private readonly IFirewallService _firewallService;
    private readonly IBrowserService _browserService;

    public StatisticsCollectionService(
        ILogger<StatisticsCollectionService> logger,
        IStatisticsService statisticsService,
        IHostsFileService hostsFileService,
        IDnsServerService dnsServerService,
        IFirewallService firewallService,
        IBrowserService browserService)
    {
        _logger = logger;
        _statisticsService = statisticsService;
        _hostsFileService = hostsFileService;
        _dnsServerService = dnsServerService;
        _firewallService = firewallService;
        _browserService = browserService;
    }

    protected override async Task ExecuteAsync(CancellationToken stoppingToken)
    {
        var collectionInterval = TimeSpan.FromMinutes(5);
        
        _logger.LogInformation("Statistics Collection Service starting");

        using var timer = new PeriodicTimer(collectionInterval);
        
        try
        {
            while (await timer.WaitForNextTickAsync(stoppingToken))
            {
                await CollectStatisticsAsync();
            }
        }
        catch (OperationCanceledException)
        {
            _logger.LogInformation("Statistics Collection Service stopping");
        }
    }

    private async Task CollectStatisticsAsync()
    {
        try
        {
            var stats = new SystemStatistics
            {
                Timestamp = DateTime.UtcNow,
                HostsFileStatus = await _hostsFileService.GetStatusAsync(),
                DnsServerStatus = await _dnsServerService.GetStatusAsync(),
                FirewallStatus = await _firewallService.GetStatusAsync(),
                DnsStatistics = await _dnsServerService.GetStatisticsAsync(),
                FirewallStatistics = await _firewallService.GetStatisticsAsync()
            };

            // Collect browser statistics
            var browsers = await _browserService.GetInstalledBrowsersAsync();
            foreach (var browser in browsers)
            {
                var browserStats = await _browserService.GetStatisticsAsync(browser.Type);
                stats.BrowserStatistics[browser.Type] = browserStats;
            }

            // Save statistics
            await _statisticsService.SaveStatisticsAsync(stats);
            
            _logger.LogDebug("Statistics collected successfully");
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error collecting statistics");
        }
    }
}
