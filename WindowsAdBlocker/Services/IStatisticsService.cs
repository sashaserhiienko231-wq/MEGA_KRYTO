using WindowsAdBlocker.Models;

namespace WindowsAdBlocker.Services;

public interface IStatisticsService
{
    Task SaveStatisticsAsync(SystemStatistics stats);
    Task<SystemStatistics> GetStatisticsAsync(DateTime? from = null, DateTime? to = null);
    Task<IEnumerable<DnsQuery>> GetRecentQueriesAsync(int limit = 100);
    Task<IEnumerable<FirewallRule>> GetTopFirewallRulesAsync(int limit = 10);
    Task<OverallStatistics> GetOverallStatisticsAsync();
    Task<bool> ExportStatisticsAsync(string filePath);
    Task<bool> ClearStatisticsAsync();
    event EventHandler<StatisticsUpdatedEventArgs>? StatisticsUpdated;
}

public class StatisticsUpdatedEventArgs : EventArgs
{
    public SystemStatistics Statistics { get; set; } = null!;
    public string Message { get; set; } = string.Empty;
}

public class SystemStatistics
{
    public DateTime Timestamp { get; set; } = DateTime.UtcNow;
    public HostsFileStatus HostsFileStatus { get; set; }
    public DnsServerStatus DnsServerStatus { get; set; }
    public FirewallStatus FirewallStatus { get; set; }
    public DnsStatistics DnsStatistics { get; set; } = null!;
    public FirewallStatistics FirewallStatistics { get; set; } = null!;
    public Dictionary<BrowserType, BrowserStatistics> BrowserStatistics { get; set; } = new();
}

public class OverallStatistics
{
    public long TotalAdsBlocked { get; set; }
    public long TotalDomainsBlocked { get; set; }
    public double TotalTrafficSaved { get; set; } // in MB
    public TimeSpan TotalUptime { get; set; }
    public DateTime StartTime { get; set; }
    public double AverageBlockRate { get; set; }
    public Dictionary<string, long> TopBlockedDomains { get; set; } = new();
    public Dictionary<BrowserType, long> BrowserStats { get; set; } = new();
}
