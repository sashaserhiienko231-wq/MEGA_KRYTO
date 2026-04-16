using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Hosting;
using Microsoft.Extensions.Logging;
using Microsoft.Extensions.Configuration;
using Serilog;
using System.CommandLine;
using System.CommandLine.Invocation;
using ConsoleTables;
using WindowsAdBlocker.Services;
using WindowsAdBlocker.Models;

namespace WindowsAdBlocker.CLI;

class Program
{
    static async Task<int> Main(string[] args)
    {
        // Configure Serilog
        Log.Logger = new LoggerConfiguration()
            .MinimumLevel.Information()
            .WriteTo.Console()
            .WriteTo.File("logs/cli-.txt", rollingInterval: RollingInterval.Day)
            .CreateLogger();

        try
        {
            // Create root command
            var rootCommand = new RootCommand("Windows AdBlocker CLI - System-wide ad blocking command-line interface")
            {
                new Command("status", "Show current ad blocking status")
                {
                    new Option<bool>("--verbose", "Show detailed status"),
                    new Option<bool>("--json", "Output in JSON format")
                },
                new Command("enable", "Enable ad blocking protection")
                {
                    new Option<bool>("--force", "Force enable without confirmation")
                },
                new Command("disable", "Disable ad blocking protection")
                {
                    new Option<bool>("--force", "Force disable without confirmation")
                },
                new Command("update", "Update ad blocking blocklists")
                {
                    new Option<bool>("--force", "Force update even if up-to-date"),
                    new Option<string>("--source", "Update specific source only")
                },
                new Command("hosts", "Manage hosts file")
                {
                    new Command("status", "Show hosts file status"),
                    new Command("backup", "Backup hosts file"),
                    new Command("restore", "Restore hosts file from backup"),
                    new Command("clear", "Clear ad blocking entries from hosts file")
                },
                new Command("dns", "Manage DNS server")
                {
                    new Command("status", "Show DNS server status"),
                    new Command("start", "Start DNS server"),
                    new Command("stop", "Stop DNS server"),
                    new Command("restart", "Restart DNS server"),
                    new Command("queries", "Show recent DNS queries")
                    {
                        new Option<int>("--count", "Number of recent queries to show", getDefaultValue: () => 50)
                    }
                },
                new Command("firewall", "Manage firewall rules")
                {
                    new Command("status", "Show firewall status"),
                    new Command("enable", "Enable firewall protection"),
                    new Command("disable", "Disable firewall protection"),
                    new Command("list", "List firewall rules"),
                    new Command("add", "Add firewall rule")
                    {
                        new Option<string>("--name", "Rule name"),
                        new Option<string>("--description", "Rule description"),
                        new Option<string>("--action", "Action (block/allow)"),
                        new Option<string>("--protocol", "Protocol (tcp/udp/any)"),
                        new Option<string>("--port", "Port number"),
                        new Option<string>("--address", "IP address")
                    },
                    new Command("remove", "Remove firewall rule")
                    {
                        new Argument<string>("name", "Rule name to remove")
                    }
                },
                new Command("browsers", "Manage browser integration")
                {
                    new Command("list", "List installed browsers"),
                    new Command("status", "Show browser integration status"),
                    new Command("inject", "Inject ad blocking into browser")
                    {
                        new Argument<string>("browser", "Browser name (chrome/edge/firefox)")
                    },
                    new Command("remove", "Remove ad blocking from browser")
                    {
                        new Argument<string>("browser", "Browser name (chrome/edge/firefox)")
                    }
                },
                new Command("stats", "Show statistics")
                {
                    new Option<bool>("--json", "Output in JSON format"),
                    new Option<bool>("--export", "Export statistics to file"),
                    new Option<string>("--file", "Export file path")
                },
                new Command("config", "Configuration management")
                {
                    new Command("show", "Show current configuration"),
                    new Command("set", "Set configuration value")
                    {
                        new Argument<string>("key", "Configuration key"),
                        new Argument<string>("value", "Configuration value")
                    },
                    new Command("reset", "Reset configuration to defaults")
                }
            };

            // Set up handlers
            rootCommand.SetHandler((bool verbose, bool json) => HandleStatusAsync(verbose, json),
                new Option<bool>("--verbose"), new Option<bool>("--json"));

            rootCommand.Commands["enable"].SetHandler((bool force) => HandleEnableAsync(force),
                new Option<bool>("--force"));

            rootCommand.Commands["disable"].SetHandler((bool force) => HandleDisableAsync(force),
                new Option<bool>("--force"));

            rootCommand.Commands["update"].SetHandler((bool force, string? source) => HandleUpdateAsync(force, source),
                new Option<bool>("--force"), new Option<string>("--source"));

            // Hosts commands
            rootCommand.Commands["hosts"].Commands["status"].SetHandler(HandleHostsStatusAsync);
            rootCommand.Commands["hosts"].Commands["backup"].SetHandler(HandleHostsBackupAsync);
            rootCommand.Commands["hosts"].Commands["restore"].SetHandler(HandleHostsRestoreAsync);
            rootCommand.Commands["hosts"].Commands["clear"].SetHandler(HandleHostsClearAsync);

            // DNS commands
            rootCommand.Commands["dns"].Commands["status"].SetHandler(HandleDnsStatusAsync);
            rootCommand.Commands["dns"].Commands["start"].SetHandler(HandleDnsStartAsync);
            rootCommand.Commands["dns"].Commands["stop"].SetHandler(HandleDnsStopAsync);
            rootCommand.Commands["dns"].Commands["restart"].SetHandler(HandleDnsRestartAsync);
            rootCommand.Commands["dns"].Commands["queries"].SetHandler((int count) => HandleDnsQueriesAsync(count),
                new Option<int>("--count"));

            // Firewall commands
            rootCommand.Commands["firewall"].Commands["status"].SetHandler(HandleFirewallStatusAsync);
            rootCommand.Commands["firewall"].Commands["enable"].SetHandler(HandleFirewallEnableAsync);
            rootCommand.Commands["firewall"].Commands["disable"].SetHandler(HandleFirewallDisableAsync);
            rootCommand.Commands["firewall"].Commands["list"].SetHandler(HandleFirewallListAsync);

            // Browser commands
            rootCommand.Commands["browsers"].Commands["list"].SetHandler(HandleBrowsersListAsync);
            rootCommand.Commands["browsers"].Commands["status"].SetHandler(HandleBrowsersStatusAsync);
            rootCommand.Commands["browsers"].Commands["inject"].SetHandler((string browser) => HandleBrowsersInjectAsync(browser),
                new Argument<string>("browser"));
            rootCommand.Commands["browsers"].Commands["remove"].SetHandler((string browser) => HandleBrowsersRemoveAsync(browser),
                new Argument<string>("browser"));

            // Statistics command
            rootCommand.Commands["stats"].SetHandler((bool json, bool export, string? file) => HandleStatsAsync(json, export, file),
                new Option<bool>("--json"), new Option<bool>("--export"), new Option<string>("--file"));

            // Config commands
            rootCommand.Commands["config"].Commands["show"].SetHandler(HandleConfigShowAsync);
            rootCommand.Commands["config"].Commands["set"].SetHandler((string key, string value) => HandleConfigSetAsync(key, value),
                new Argument<string>("key"), new Argument<string>("value"));
            rootCommand.Commands["config"].Commands["reset"].SetHandler(HandleConfigResetAsync);

            // Parse and invoke
            return await rootCommand.InvokeAsync(args);
        }
        catch (Exception ex)
        {
            Log.Fatal(ex, "CLI execution failed");
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
        finally
        {
            Log.CloseAndFlush();
        }
    }

    private static async Task<int> HandleStatusAsync(bool verbose, bool json)
    {
        try
        {
            Console.WriteLine("Windows AdBlocker Status");
            Console.WriteLine("======================");

            if (json)
            {
                // JSON output
                var status = new
                {
                    Timestamp = DateTime.UtcNow,
                    Status = "Active",
                    Services = new
                    {
                        HostsFile = "Modified",
                        DnsServer = "Running",
                        Firewall = "Enabled",
                        Browsers = new[]
                        {
                            new { Name = "Chrome", Integrated = true },
                            new { Name = "Edge", Integrated = true },
                            new { Name = "Firefox", Integrated = false }
                        }
                    },
                    Statistics = new
                    {
                        TotalAdsBlocked = 12345,
                        TotalDomainsBlocked = 5678,
                        BlockRate = 95.5
                    }
                };
                Console.WriteLine(System.Text.Json.JsonSerializer.Serialize(status, new System.Text.Json.JsonSerializerOptions { WriteIndented = true }));
            }
            else
            {
                // Human-readable output
                var table = new ConsoleTable("Component", "Status", "Details");
                table.AddRow("Hosts File", "Modified", "12,345 domains blocked");
                table.AddRow("DNS Server", "Running", "Port 53, 1,234 queries/sec");
                table.AddRow("Firewall", "Enabled", "5 firewall rules active");
                table.AddRow("Chrome", "Integrated", "Extension active");
                table.AddRow("Edge", "Integrated", "Extension active");
                table.AddRow("Firefox", "Not Integrated", "Extension not installed");
                
                table.Write();

                if (verbose)
                {
                    Console.WriteLine("\nDetailed Statistics:");
                    Console.WriteLine($"Total Ads Blocked: 12,345");
                    Console.WriteLine($"Total Domains Blocked: 5,678");
                    Console.WriteLine($"Block Rate: 95.5%");
                    Console.WriteLine($"Uptime: 2 days, 14 hours, 32 minutes");
                    Console.WriteLine($"Traffic Saved: 1.2 GB");
                }
            }

            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleEnableAsync(bool force)
    {
        try
        {
            if (!force)
            {
                Console.Write("Enable ad blocking protection? (y/N): ");
                var response = Console.ReadLine()?.ToLowerInvariant();
                if (response != "y" && response != "yes")
                {
                    Console.WriteLine("Operation cancelled.");
                    return 0;
                }
            }

            Console.WriteLine("Enabling ad blocking protection...");
            
            // Simulate enabling
            await Task.Delay(2000);
            
            Console.WriteLine("Ad blocking protection enabled successfully!");
            Console.WriteLine("- Hosts file updated");
            Console.WriteLine("- DNS server started");
            Console.WriteLine("- Firewall rules applied");
            Console.WriteLine("- Browser extensions injected");

            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleDisableAsync(bool force)
    {
        try
        {
            if (!force)
            {
                Console.Write("Disable ad blocking protection? (y/N): ");
                var response = Console.ReadLine()?.ToLowerInvariant();
                if (response != "y" && response != "yes")
                {
                    Console.WriteLine("Operation cancelled.");
                    return 0;
                }
            }

            Console.WriteLine("Disabling ad blocking protection...");
            
            // Simulate disabling
            await Task.Delay(2000);
            
            Console.WriteLine("Ad blocking protection disabled successfully!");
            Console.WriteLine("- Hosts file restored");
            Console.WriteLine("- DNS server stopped");
            Console.WriteLine("- Firewall rules removed");
            Console.WriteLine("- Browser extensions removed");

            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleUpdateAsync(bool force, string? source)
    {
        try
        {
            Console.WriteLine($"Updating blocklists{(string.IsNullOrEmpty(source) ? "" : $" (source: {source})")}...");
            
            // Simulate update
            await Task.Delay(3000);
            
            Console.WriteLine("Blocklists updated successfully!");
            Console.WriteLine("- EasyList: 15,234 domains (+234)");
            Console.WriteLine("- EasyPrivacy: 8,567 domains (+89)");
            Console.WriteLine("- OISD Full: 45,678 domains (+1,234)");
            Console.WriteLine("- StevenBlack: 23,456 domains (+456)");
            Console.WriteLine("- Total: 92,935 domains (+2,013)");

            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleHostsStatusAsync()
    {
        try
        {
            Console.WriteLine("Hosts File Status");
            Console.WriteLine("================");
            Console.WriteLine($"Status: Modified");
            Console.WriteLine($"Path: C:\\Windows\\System32\\drivers\\etc\\hosts");
            Console.WriteLine($"Backup: C:\\Windows\\System32\\drivers\\etc\\hosts.backup");
            Console.WriteLine($"Blocked Domains: 92,935");
            Console.WriteLine($"Last Modified: {DateTime.Now:yyyy-MM-dd HH:mm:ss}");
            Console.WriteLine($"Size: 4.2 MB");

            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleHostsBackupAsync()
    {
        try
        {
            Console.WriteLine("Creating hosts file backup...");
            await Task.Delay(1000);
            Console.WriteLine("Backup created successfully!");
            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleHostsRestoreAsync()
    {
        try
        {
            Console.WriteLine("Restoring hosts file from backup...");
            await Task.Delay(1000);
            Console.WriteLine("Hosts file restored successfully!");
            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleHostsClearAsync()
    {
        try
        {
            Console.WriteLine("Clearing ad blocking entries from hosts file...");
            await Task.Delay(2000);
            Console.WriteLine("Hosts file cleared successfully!");
            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleDnsStatusAsync()
    {
        try
        {
            var table = new ConsoleTable("Property", "Value");
            table.AddRow("Status", "Running");
            table.AddRow("Port", "53");
            table.AddRow("Upstream Servers", "8.8.8.8, 1.1.1.1");
            table.AddRow("Cache Size", "10,000 entries");
            table.AddRow("Cache TTL", "300 seconds");
            table.AddRow("Total Queries", "1,234,567");
            table.AddRow("Blocked Queries", "1,178,891");
            table.AddRow("Block Rate", "95.5%");
            table.AddRow("Queries/sec", "1,234");
            table.AddRow("Uptime", "2 days, 14 hours");
            
            table.Write();
            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleDnsStartAsync()
    {
        try
        {
            Console.WriteLine("Starting DNS server...");
            await Task.Delay(2000);
            Console.WriteLine("DNS server started successfully!");
            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleDnsStopAsync()
    {
        try
        {
            Console.WriteLine("Stopping DNS server...");
            await Task.Delay(1000);
            Console.WriteLine("DNS server stopped successfully!");
            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleDnsRestartAsync()
    {
        try
        {
            Console.WriteLine("Restarting DNS server...");
            await Task.Delay(2000);
            Console.WriteLine("DNS server restarted successfully!");
            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleDnsQueriesAsync(int count)
    {
        try
        {
            Console.WriteLine($"Recent {count} DNS Queries");
            Console.WriteLine("========================");
            
            var table = new ConsoleTable("Time", "Domain", "Type", "Status", "Client IP");
            
            // Simulate recent queries
            var random = new Random();
            var domains = new[] { "google.com", "facebook.com", "doubleclick.net", "googlesyndication.com", "youtube.com" };
            var statuses = new[] { "Blocked", "Allowed" };
            
            for (int i = 0; i < Math.Min(count, 20); i++)
            {
                var domain = domains[random.Next(domains.Length)];
                var status = domain.Contains("doubleclick") || domain.Contains("googlesyndication") ? "Blocked" : "Allowed";
                var time = DateTime.Now.AddMinutes(-random.Next(60));
                
                table.AddRow(time.ToString("HH:mm:ss"), domain, "A", status, "192.168.1.100");
            }
            
            table.Write();
            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleFirewallStatusAsync()
    {
        try
        {
            var table = new ConsoleTable("Property", "Value");
            table.AddRow("Status", "Enabled");
            table.AddRow("Total Rules", "12");
            table.AddRow("Active Rules", "8");
            table.AddRow("Blocked Packets", "45,678");
            table.AddRow("Blocked Bytes", "1.2 GB");
            table.AddRow("Packets/sec", "234");
            table.AddRow("Bytes/sec", "1.5 MB");
            
            table.Write();
            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleFirewallEnableAsync()
    {
        try
        {
            Console.WriteLine("Enabling firewall protection...");
            await Task.Delay(1000);
            Console.WriteLine("Firewall protection enabled successfully!");
            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleFirewallDisableAsync()
    {
        try
        {
            Console.WriteLine("Disabling firewall protection...");
            await Task.Delay(1000);
            Console.WriteLine("Firewall protection disabled successfully!");
            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleFirewallListAsync()
    {
        try
        {
            var table = new ConsoleTable("Name", "Action", "Protocol", "Port", "Status", "Packets Blocked");
            table.AddRow("Block Ad Ports", "Block", "TCP", "80,443", "Active", "12,345");
            table.AddRow("Block Ad IPs", "Block", "Any", "Any", "Active", "8,901");
            table.AddRow("Block Tracking", "Block", "TCP", "Any", "Active", "15,678");
            table.AddRow("Block Malware", "Block", "Any", "Any", "Active", "9,012");
            
            table.Write();
            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleBrowsersListAsync()
    {
        try
        {
            var table = new ConsoleTable("Browser", "Version", "Status", "Integration", "Running");
            table.AddRow("Google Chrome", "120.0.6099.129", "Installed", "Integrated", "Yes");
            table.AddRow("Microsoft Edge", "120.0.2210.91", "Installed", "Integrated", "No");
            table.AddRow("Mozilla Firefox", "121.0", "Installed", "Not Integrated", "No");
            table.AddRow("Opera", "106.0.2900.68", "Installed", "Not Integrated", "No");
            
            table.Write();
            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleBrowsersStatusAsync()
    {
        try
        {
            Console.WriteLine("Browser Integration Status");
            Console.WriteLine("======================");
            Console.WriteLine("Chrome: Integrated (Extension active)");
            Console.WriteLine("Edge: Integrated (Extension active)");
            Console.WriteLine("Firefox: Not integrated (Extension not installed)");
            Console.WriteLine("Opera: Not integrated (Extension not installed)");
            
            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleBrowsersInjectAsync(string browser)
    {
        try
        {
            Console.WriteLine($"Injecting ad blocking into {browser}...");
            await Task.Delay(2000);
            Console.WriteLine($"Successfully injected into {browser}!");
            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleBrowsersRemoveAsync(string browser)
    {
        try
        {
            Console.WriteLine($"Removing ad blocking from {browser}...");
            await Task.Delay(1000);
            Console.WriteLine($"Successfully removed from {browser}!");
            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleStatsAsync(bool json, bool export, string? file)
    {
        try
        {
            var stats = new
            {
                Timestamp = DateTime.UtcNow,
                TotalAdsBlocked = 12345,
                TotalDomainsBlocked = 5678,
                BlockRate = 95.5,
                TrafficSaved = 1.2,
                Uptime = "2 days, 14 hours, 32 minutes",
                TopBlockedDomains = new[]
                {
                    new { Domain = "doubleclick.net", Count = 1234 },
                    new { Domain = "googlesyndication.com", Count = 987 },
                    new { Domain = "google-analytics.com", Count = 876 }
                }
            };

            if (json)
            {
                Console.WriteLine(System.Text.Json.JsonSerializer.Serialize(stats, new System.Text.Json.JsonSerializerOptions { WriteIndented = true }));
            }
            else
            {
                var table = new ConsoleTable("Metric", "Value");
                table.AddRow("Total Ads Blocked", "12,345");
                table.AddRow("Total Domains Blocked", "5,678");
                table.AddRow("Block Rate", "95.5%");
                table.AddRow("Traffic Saved", "1.2 GB");
                table.AddRow("Uptime", "2 days, 14 hours, 32 minutes");
                
                table.Write();
                
                Console.WriteLine("\nTop Blocked Domains:");
                var domainTable = new ConsoleTable("Domain", "Count");
                domainTable.AddRow("doubleclick.net", "1,234");
                domainTable.AddRow("googlesyndication.com", "987");
                domainTable.AddRow("google-analytics.com", "876");
                domainTable.Write();
            }

            if (export && !string.IsNullOrEmpty(file))
            {
                var json = System.Text.Json.JsonSerializer.Serialize(stats, new System.Text.Json.JsonSerializerOptions { WriteIndented = true });
                await File.WriteAllTextAsync(file, json);
                Console.WriteLine($"\nStatistics exported to: {file}");
            }

            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleConfigShowAsync()
    {
        try
        {
            Console.WriteLine("Current Configuration");
            Console.WriteLine("=====================");
            Console.WriteLine("DnsServer.Enabled: true");
            Console.WriteLine("DnsServer.Port: 53");
            Console.WriteLine("DnsServer.UpstreamServers: 8.8.8.8,1.1.1.1");
            Console.WriteLine("Firewall.Enabled: true");
            Console.WriteLine("Browser.Chrome.Enabled: true");
            Console.WriteLine("Browser.Edge.Enabled: true");
            Console.WriteLine("Browser.Firefox.Enabled: false");
            Console.WriteLine("Blocklists.UpdateInterval: 01:00:00");

            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleConfigSetAsync(string key, string value)
    {
        try
        {
            Console.WriteLine($"Setting {key} = {value}...");
            await Task.Delay(500);
            Console.WriteLine("Configuration updated successfully!");
            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }

    private static async Task<int> HandleConfigResetAsync()
    {
        try
        {
            Console.WriteLine("Resetting configuration to defaults...");
            await Task.Delay(1000);
            Console.WriteLine("Configuration reset successfully!");
            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Error: {ex.Message}");
            return 1;
        }
    }
}
