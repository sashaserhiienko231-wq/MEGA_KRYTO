using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Hosting;
using Microsoft.Extensions.Logging;
using Microsoft.Extensions.Configuration;
using Serilog;
using System.Windows;
using WindowsAdBlocker.Services;
using WindowsAdBlocker.ViewModels;
using WindowsAdBlocker.Views;
using WindowsAdBlocker.Models;

namespace WindowsAdBlocker;

public partial class App : Application
{
    private IHost? _host;

    protected override async void OnStartup(StartupEventArgs e)
    {
        // Configure Serilog
        Log.Logger = new LoggerConfiguration()
            .MinimumLevel.Debug()
            .WriteTo.File("logs/adblocker-.txt", rollingInterval: RollingInterval.Day)
            .WriteTo.Debug()
            .CreateLogger();

        try
        {
            // Create host
            _host = Host.CreateDefaultBuilder()
                .UseSerilog()
                .ConfigureServices((context, services) =>
                {
                    ConfigureServices(services, context.Configuration);
                })
                .Build();

            // Initialize services
            await _host.StartAsync();

            // Show main window
            var mainWindow = _host.Services.GetRequiredService<MainWindow>();
            mainWindow.Show();
        }
        catch (Exception ex)
        {
            Log.Fatal(ex, "Application failed to start");
            MessageBox.Show($"Application failed to start: {ex.Message}", "Error", 
                MessageBoxButton.OK, MessageBoxImage.Error);
            Shutdown();
        }
    }

    private void ConfigureServices(IServiceCollection services, IConfiguration configuration)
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

        // ViewModels
        services.AddTransient<MainWindowViewModel>();
        services.AddTransient<SettingsViewModel>();
        services.AddTransient<StatisticsViewModel>();

        // Views
        services.AddTransient<MainWindow>();
        services.AddTransient<SettingsWindow>();
        services.AddTransient<StatisticsWindow>();
    }

    protected override async void OnExit(ExitEventArgs e)
    {
        if (_host != null)
        {
            await _host.StopAsync();
            _host.Dispose();
        }

        Log.CloseAndFlush();
        base.OnExit(e);
    }
}
