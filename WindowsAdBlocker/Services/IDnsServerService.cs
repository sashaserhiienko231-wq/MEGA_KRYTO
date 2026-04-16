using WindowsAdBlocker.Models;

namespace WindowsAdBlocker.Services;

public interface IDnsServerService
{
    Task<bool> StartAsync();
    Task<bool> StopAsync();
    Task<bool> IsRunningAsync();
    Task<DnsServerStatus> GetStatusAsync();
    Task<IEnumerable<DnsQuery>> GetRecentQueriesAsync();
    Task<bool> UpdateBlocklistAsync(IEnumerable<BlockedDomain> domains);
    Task<DnsStatistics> GetStatisticsAsync();
    event EventHandler<DnsQueryEventArgs>? QueryReceived;
    event EventHandler<DnsServerStatusChangedEventArgs>? StatusChanged;
}

public class DnsQueryEventArgs : EventArgs
{
    public string Domain { get; set; } = string.Empty;
    public string ClientIP { get; set; } = string.Empty;
    public QueryType Type { get; set; }
    public bool IsBlocked { get; set; }
    public DateTime Timestamp { get; set; } = DateTime.UtcNow;
    public string? BlockedReason { get; set; }
}

public class DnsServerStatusChangedEventArgs : EventArgs
{
    public DnsServerStatus Status { get; set; }
    public string Message { get; set; } = string.Empty;
}

public enum DnsServerStatus
{
    Stopped,
    Starting,
    Running,
    Stopping,
    Error
}

public class DnsQuery
{
    public string Domain { get; set; } = string.Empty;
    public string ClientIP { get; set; } = string.Empty;
    public QueryType Type { get; set; }
    public bool IsBlocked { get; set; }
    public DateTime Timestamp { get; set; } = DateTime.UtcNow;
    public string? BlockedReason { get; set; }
    public TimeSpan ResponseTime { get; set; }
}

public class DnsStatistics
{
    public long TotalQueries { get; set; }
    public long BlockedQueries { get; set; }
    public long CachedQueries { get; set; }
    public double BlockRate => TotalQueries > 0 ? (double)BlockedQueries / TotalQueries * 100 : 0;
    public double CacheHitRate => TotalQueries > 0 ? (double)CachedQueries / TotalQueries * 100 : 0;
    public TimeSpan AverageResponseTime { get; set; }
    public DateTime StartTime { get; set; }
    public long QueriesPerSecond => CalculateQueriesPerSecond();

    private long CalculateQueriesPerSecond()
    {
        if (StartTime == DateTime.MinValue) return 0;
        var elapsed = DateTime.UtcNow - StartTime;
        return elapsed.TotalSeconds > 0 ? TotalQueries / (long)elapsed.TotalSeconds : 0;
    }
}

public enum QueryType
{
    A = 1,
    AAAA = 28,
    CNAME = 5,
    MX = 15,
    TXT = 16,
    NS = 2,
    SOA = 6,
    PTR = 12,
    SRV = 33
}
