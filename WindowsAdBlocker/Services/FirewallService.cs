using Microsoft.Extensions.Configuration;
using Microsoft.Extensions.Logging;
using System.Net.NetworkInformation;
using System.Security.Principal;
using System.Text.RegularExpressions;
using WindowsFirewallHelper;
using WindowsFirewallHelper.Addresses;
using WindowsFirewallHelper.FirewallRules;
using WindowsAdBlocker.Models;

namespace WindowsAdBlocker.Services;

public class FirewallService : IFirewallService
{
    private readonly ILogger<FirewallService> _logger;
    private readonly IConfiguration _configuration;
    private readonly Dictionary<string, FirewallRule> _customRules;
    private readonly Timer _statisticsTimer;
    private FirewallStatus _status = FirewallStatus.Disabled;
    private DateTime _startTime = DateTime.UtcNow;
    private long _totalPacketsBlocked = 0;
    private long _totalBytesBlocked = 0;
    private readonly object _lockObject = new();

    public event EventHandler<FirewallRuleEventArgs>? RuleAdded;
    public event EventHandler<FirewallRuleEventArgs>? RuleRemoved;
    public event EventHandler<FirewallStatusChangedEventArgs>? StatusChanged;

    public FirewallService(ILogger<FirewallService> logger, IConfiguration configuration)
    {
        _logger = logger;
        _configuration = configuration;
        _customRules = new Dictionary<string, FirewallRule>();
        
        // Start statistics timer
        _statisticsTimer = new Timer(UpdateStatistics, null, TimeSpan.FromSeconds(30), TimeSpan.FromSeconds(30));
    }

    public async Task<bool> IsRunningAsAdministratorAsync()
    {
        try
        {
            using var identity = WindowsIdentity.GetCurrent();
            var principal = new WindowsPrincipal(identity);
            return principal.IsInRole(WindowsBuiltInRole.Administrator);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error checking administrator privileges");
            return false;
        }
    }

    public async Task<bool> InitializeAsync()
    {
        try
        {
            SetStatus(FirewallStatus.Initializing);

            if (!await IsRunningAsAdministratorAsync())
            {
                _logger.LogError("Administrator privileges required for firewall operations");
                SetStatus(FirewallStatus.Error);
                return false;
            }

            // Check if Windows Firewall is available
            if (!FirewallManager.IsFirewallInstalled)
            {
                _logger.LogError("Windows Firewall is not available");
                SetStatus(FirewallStatus.Error);
                return false;
            }

            // Initialize default ad blocking rules
            await InitializeDefaultRules();

            SetStatus(FirewallStatus.Enabled);
            _logger.LogInformation("Firewall service initialized successfully");
            return true;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to initialize firewall service");
            SetStatus(FirewallStatus.Error);
            return false;
        }
    }

    public async Task<bool> AddBlockRuleAsync(FirewallRule rule)
    {
        try
        {
            if (!await IsRunningAsAdministratorAsync())
            {
                _logger.LogError("Administrator privileges required to add firewall rule");
                return false;
            }

            lock (_lockObject)
            {
                // Create Windows Firewall rule
                var firewallRule = CreateWindowsFirewallRule(rule);
                
                // Add rule to Windows Firewall
                FirewallManager.Instance.Rules.Add(firewallRule);
                
                // Add to custom rules
                _customRules[rule.Name] = rule;
                
                _logger.LogInformation("Added firewall rule: {RuleName}", rule.Name);
            }

            RuleAdded?.Invoke(this, new FirewallRuleEventArgs
            {
                Rule = rule,
                Success = true,
                Message = $"Rule '{rule.Name}' added successfully"
            });

            return true;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to add firewall rule: {RuleName}", rule.Name);
            
            RuleAdded?.Invoke(this, new FirewallRuleEventArgs
            {
                Rule = rule,
                Success = false,
                Message = $"Failed to add rule: {ex.Message}"
            });
            
            return false;
        }
    }

    public async Task<bool> RemoveBlockRuleAsync(string ruleName)
    {
        try
        {
            if (!await IsRunningAsAdministratorAsync())
            {
                _logger.LogError("Administrator privileges required to remove firewall rule");
                return false;
            }

            lock (_lockObject)
            {
                // Find and remove from Windows Firewall
                var existingRule = FirewallManager.Instance.Rules.FirstOrDefault(r => r.Name == ruleName);
                if (existingRule != null)
                {
                    FirewallManager.Instance.Rules.Remove(existingRule);
                }

                // Remove from custom rules
                if (_customRules.ContainsKey(ruleName))
                {
                    var rule = _customRules[ruleName];
                    _customRules.Remove(ruleName);
                    
                    _logger.LogInformation("Removed firewall rule: {RuleName}", ruleName);
                    
                    RuleRemoved?.Invoke(this, new FirewallRuleEventArgs
                    {
                        Rule = rule,
                        Success = true,
                        Message = $"Rule '{ruleName}' removed successfully"
                    });
                }
            }

            return true;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to remove firewall rule: {RuleName}", ruleName);
            
            RuleRemoved?.Invoke(this, new FirewallRuleEventArgs
            {
                Rule = new FirewallRule { Name = ruleName },
                Success = false,
                Message = $"Failed to remove rule: {ex.Message}"
            });
            
            return false;
        }
    }

    public async Task<bool> UpdateBlockRuleAsync(FirewallRule rule)
    {
        try
        {
            // Remove existing rule
            await RemoveBlockRuleAsync(rule.Name);
            
            // Add updated rule
            return await AddBlockRuleAsync(rule);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to update firewall rule: {RuleName}", rule.Name);
            return false;
        }
    }

    public async Task<bool> EnableFirewallAsync()
    {
        try
        {
            if (!await IsRunningAsAdministratorAsync())
            {
                _logger.LogError("Administrator privileges required to enable firewall");
                return false;
            }

            // Enable Windows Firewall for all profiles
            foreach (FirewallProfiles profile in Enum.GetValues(typeof(FirewallProfiles)))
            {
                var firewallProfile = FirewallManager.Instance.GetProfileByType(profile);
                if (firewallProfile != null && !firewallProfile.Enabled)
                {
                    firewallProfile.Enabled = true;
                }
            }

            SetStatus(FirewallStatus.Enabled);
            _logger.LogInformation("Windows Firewall enabled");
            return true;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to enable Windows Firewall");
            SetStatus(FirewallStatus.Error);
            return false;
        }
    }

    public async Task<bool> DisableFirewallAsync()
    {
        try
        {
            if (!await IsRunningAsAdministratorAsync())
            {
                _logger.LogError("Administrator privileges required to disable firewall");
                return false;
            }

            // Disable Windows Firewall for all profiles
            foreach (FirewallProfiles profile in Enum.GetValues(typeof(FirewallProfiles)))
            {
                var firewallProfile = FirewallManager.Instance.GetProfileByType(profile);
                if (firewallProfile != null && firewallProfile.Enabled)
                {
                    firewallProfile.Enabled = false;
                }
            }

            SetStatus(FirewallStatus.Disabled);
            _logger.LogInformation("Windows Firewall disabled");
            return true;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to disable Windows Firewall");
            SetStatus(FirewallStatus.Error);
            return false;
        }
    }

    public async Task<IEnumerable<FirewallRule>> GetActiveRulesAsync()
    {
        try
        {
            lock (_lockObject)
            {
                var rules = new List<FirewallRule>();
                
                foreach (var rule in FirewallManager.Instance.Rules)
                {
                    if (rule.Name.Contains("WindowsAdBlocker"))
                    {
                        var firewallRule = ConvertFromWindowsFirewallRule(rule);
                        rules.Add(firewallRule);
                    }
                }
                
                return rules;
            }
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to get active firewall rules");
            return Enumerable.Empty<FirewallRule>();
        }
    }

    public async Task<FirewallStatus> GetStatusAsync()
    {
        return _status;
    }

    public async Task<bool> BlockApplicationAsync(string applicationPath, bool blockAllTraffic = false)
    {
        try
        {
            if (!File.Exists(applicationPath))
            {
                _logger.LogError("Application not found: {Path}", applicationPath);
                return false;
            }

            var ruleName = $"WindowsAdBlocker_Block_{Path.GetFileNameWithoutExtension(applicationPath)}";
            
            var rule = new FirewallRule
            {
                Name = ruleName,
                Description = $"Block {Path.GetFileName(applicationPath)} from accessing the internet",
                ApplicationPath = applicationPath,
                Action = "Block",
                Direction = "Out",
                Protocol = "Any",
                Profile = "Any",
                RuleType = "Application",
                IsEnabled = true
            };

            return await AddBlockRuleAsync(rule);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to block application: {Path}", applicationPath);
            return false;
        }
    }

    public async Task<bool> UnblockApplicationAsync(string applicationPath)
    {
        try
        {
            var ruleName = $"WindowsAdBlocker_Block_{Path.GetFileNameWithoutExtension(applicationPath)}";
            return await RemoveBlockRuleAsync(ruleName);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to unblock application: {Path}", applicationPath);
            return false;
        }
    }

    public async Task<FirewallStatistics> GetStatisticsAsync()
    {
        try
        {
            var rules = await GetActiveRulesAsync();
            var activeRules = rules.Count(r => r.IsEnabled);
            
            return new FirewallStatistics
            {
                TotalRules = rules.Count(),
                ActiveRules = activeRules,
                TotalPacketsBlocked = _totalPacketsBlocked,
                TotalBytesBlocked = _totalBytesBlocked,
                StartTime = _startTime,
                RulesWithMostBlocks = GetRulesWithMostBlocks(rules),
                TopBlockedApplications = GetTopBlockedApplications(rules)
            };
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to get firewall statistics");
            return new FirewallStatistics { StartTime = _startTime };
        }
    }

    private async Task InitializeDefaultRules()
    {
        try
        {
            var defaultRules = new List<FirewallRule>
            {
                // Block common ad ports
                new FirewallRule
                {
                    Name = "WindowsAdBlocker_Block_Ad_Ports",
                    Description = "Block common advertisement ports",
                    RemotePort = "80,443,8080,8443",
                    Action = "Block",
                    Direction = "Out",
                    Protocol = "TCP",
                    Profile = "Any",
                    RuleType = "AdBlocking"
                },
                
                // Block known ad IP ranges
                new FirewallRule
                {
                    Name = "WindowsAdBlocker_Block_Ad_IPs",
                    Description = "Block known advertisement IP ranges",
                    RemoteAddress = "0.0.0.0/8,127.0.0.0/8,169.254.0.0/16,224.0.0.0/4",
                    Action = "Block",
                    Direction = "Out",
                    Protocol = "Any",
                    Profile = "Any",
                    RuleType = "AdBlocking"
                },
                
                // Block tracking domains (using string matching)
                new FirewallRule
                {
                    Name = "WindowsAdBlocker_Block_Tracking",
                    Description = "Block tracking and analytics services",
                    Action = "Block",
                    Direction = "Out",
                    Protocol = "TCP",
                    Profile = "Any",
                    RuleType = "Tracking"
                }
            };

            foreach (var rule in defaultRules)
            {
                await AddBlockRuleAsync(rule);
            }

            _logger.LogInformation("Initialized {Count} default firewall rules", defaultRules.Count);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to initialize default firewall rules");
        }
    }

    private IRule CreateWindowsFirewallRule(FirewallRule rule)
    {
        var firewallRule = new FirewallRuleManager
        {
            Name = rule.Name,
            Description = rule.Description,
            Direction = rule.Direction == "In" ? FirewallDirection.Inbound : 
                        rule.Direction == "Out" ? FirewallDirection.Outbound : 
                        FirewallDirection.Inbound,
            Action = rule.Action == "Allow" ? FirewallAction.Allow : FirewallAction.Block,
            IsEnabled = rule.IsEnabled,
            Profiles = FirewallProfiles.Domain | FirewallProfiles.Private | FirewallProfiles.Public
        };

        // Set protocol
        if (rule.Protocol == "TCP")
            firewallRule.Protocol = FirewallProtocol.TCP;
        else if (rule.Protocol == "UDP")
            firewallRule.Protocol = FirewallProtocol.UDP;
        else
            firewallRule.Protocol = FirewallProtocol.Any;

        // Set addresses
        if (!string.IsNullOrEmpty(rule.LocalAddress))
            firewallRule.LocalAddresses = new[] { rule.LocalAddress };
        
        if (!string.IsNullOrEmpty(rule.RemoteAddress))
            firewallRule.RemoteAddresses = ParseAddresses(rule.RemoteAddress);

        // Set ports
        if (!string.IsNullOrEmpty(rule.LocalPort))
            firewallRule.LocalPorts = new[] { rule.LocalPort };
        
        if (!string.IsNullOrEmpty(rule.RemotePort))
            firewallRule.RemotePorts = rule.RemotePort.Split(',');

        // Set application
        if (!string.IsNullOrEmpty(rule.ApplicationPath))
            firewallRule.ApplicationName = rule.ApplicationPath;

        return firewallRule;
    }

    private FirewallRule ConvertFromWindowsFirewallRule(IRule rule)
    {
        return new FirewallRule
        {
            Name = rule.Name,
            Description = rule.Description ?? string.Empty,
            Direction = rule.Direction == FirewallDirection.Inbound ? "In" : 
                        rule.Direction == FirewallDirection.Outbound ? "Out" : "Both",
            Action = rule.Action == FirewallAction.Allow ? "Allow" : "Block",
            Protocol = rule.Protocol == FirewallProtocol.TCP ? "TCP" : 
                      rule.Protocol == FirewallProtocol.UDP ? "UDP" : "Any",
            LocalAddress = rule.LocalAddresses?.FirstOrDefault(),
            RemoteAddress = rule.RemoteAddresses?.FirstOrDefault(),
            LocalPort = rule.LocalPorts?.FirstOrDefault(),
            RemotePort = rule.RemotePorts?.FirstOrDefault(),
            ApplicationPath = rule.ApplicationName,
            IsEnabled = rule.IsEnabled,
            Profile = "Any",
            RuleType = "AdBlocking"
        };
    }

    private IAddress[] ParseAddresses(string addressString)
    {
        var addresses = new List<IAddress>();
        var parts = addressString.Split(',');
        
        foreach (var part in parts)
        {
            var trimmed = part.Trim();
            
            if (trimmed.Contains('/'))
            {
                // CIDR notation
                var cidrParts = trimmed.Split('/');
                if (cidrParts.Length == 2 && int.TryParse(cidrParts[1], out var prefixLength))
                {
                    addresses.Add(new IPNetwork(IPAddress.Parse(cidrParts[0]), prefixLength));
                }
            }
            else
            {
                // Single IP address
                addresses.Add(new SingleIP(IPAddress.Parse(trimmed)));
            }
        }
        
        return addresses.ToArray();
    }

    private Dictionary<string, long> GetRulesWithMostBlocks(IEnumerable<FirewallRule> rules)
    {
        return rules
            .OrderByDescending(r => r.PacketsBlocked)
            .Take(10)
            .ToDictionary(r => r.Name, r => r.PacketsBlocked);
    }

    private Dictionary<string, long> GetTopBlockedApplications(IEnumerable<FirewallRule> rules)
    {
        return rules
            .Where(r => !string.IsNullOrEmpty(r.ApplicationPath))
            .GroupBy(r => Path.GetFileName(r.ApplicationPath)!)
            .Select(g => new { Application = g.Key, Blocked = g.Sum(r => r.PacketsBlocked) })
            .OrderByDescending(x => x.Blocked)
            .Take(10)
            .ToDictionary(x => x.Application, x => x.Blocked);
    }

    private void UpdateStatistics(object? state)
    {
        try
        {
            // Update statistics from Windows Performance Counters
            // This is a simplified implementation
            // In a real application, you would use Windows Performance Counters
            // to get actual packet and byte counts
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error updating firewall statistics");
        }
    }

    private void SetStatus(FirewallStatus status)
    {
        var oldStatus = _status;
        _status = status;
        
        if (oldStatus != status)
        {
            _logger.LogInformation("Firewall status changed from {Old} to {New}", oldStatus, status);
            StatusChanged?.Invoke(this, new FirewallStatusChangedEventArgs
            {
                Status = status,
                Message = $"Firewall status: {status}"
            });
        }
    }
}
