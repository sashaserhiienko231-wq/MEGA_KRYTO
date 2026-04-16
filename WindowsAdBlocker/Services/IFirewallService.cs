using WindowsAdBlocker.Models;

namespace WindowsAdBlocker.Services;

public interface IFirewallService
{
    Task<bool> IsRunningAsAdministratorAsync();
    Task<bool> InitializeAsync();
    Task<bool> AddBlockRuleAsync(FirewallRule rule);
    Task<bool> RemoveBlockRuleAsync(string ruleName);
    Task<bool> UpdateBlockRuleAsync(FirewallRule rule);
    Task<bool> EnableFirewallAsync();
    Task<bool> DisableFirewallAsync();
    Task<IEnumerable<FirewallRule>> GetActiveRulesAsync();
    Task<FirewallStatus> GetStatusAsync();
    Task<bool> BlockApplicationAsync(string applicationPath, bool blockAllTraffic = false);
    Task<bool> UnblockApplicationAsync(string applicationPath);
    Task<FirewallStatistics> GetStatisticsAsync();
    event EventHandler<FirewallRuleEventArgs>? RuleAdded;
    event EventHandler<FirewallRuleEventArgs>? RuleRemoved;
    event EventHandler<FirewallStatusChangedEventArgs>? StatusChanged;
}

public class FirewallRuleEventArgs : EventArgs
{
    public FirewallRule Rule { get; set; } = null!;
    public bool Success { get; set; }
    public string Message { get; set; } = string.Empty;
}

public class FirewallStatusChangedEventArgs : EventArgs
{
    public FirewallStatus Status { get; set; }
    public string Message { get; set; } = string.Empty;
}

public enum FirewallStatus
{
    Disabled,
    Enabled,
    Error,
    Initializing
}

public class FirewallRule
{
    public string Name { get; set; } = string.Empty;
    public string Description { get; set; } = string.Empty;
    public string Direction { get; set; } = "Out"; // In, Out, Both
    public string Action { get; set; } = "Block"; // Allow, Block
    public string Protocol { get; set; } = "Any"; // TCP, UDP, Any
    public string? LocalAddress { get; set; }
    public string? RemoteAddress { get; set; }
    public string? LocalPort { get; set; }
    public string? RemotePort { get; set; }
    public string? ApplicationPath { get; set; }
    public bool IsEnabled { get; set; } = true;
    public DateTime CreatedDate { get; set; } = DateTime.UtcNow;
    public DateTime LastModified { get; set; } = DateTime.UtcNow;
    public string Profile { get; set; } = "Any"; // Domain, Private, Public, Any
    public string RuleType { get; set; } = "Custom"; // AdBlocking, Tracking, Malware, Custom
    public long PacketsBlocked { get; set; } = 0;
    public long BytesBlocked { get; set; } = 0;
}

public class FirewallStatistics
{
    public long TotalRules { get; set; }
    public long ActiveRules { get; set; }
    public long TotalPacketsBlocked { get; set; }
    public long TotalBytesBlocked { get; set; }
    public long PacketsPerSecond { get; set; }
    public long BytesPerSecond { get; set; }
    public DateTime StartTime { get; set; }
    public TimeSpan Uptime => DateTime.UtcNow - StartTime;
    public Dictionary<string, long> RulesWithMostBlocks { get; set; } = new();
    public Dictionary<string, long> TopBlockedApplications { get; set; } = new();
}

public enum FirewallProfile
{
    Domain,
    Private,
    Public,
    Any
}

public enum FirewallAction
{
    Allow,
    Block
}

public enum FirewallDirection
{
    In,
    Out,
    Both
}

public enum FirewallProtocol
{
    TCP,
    UDP,
    Any
}
