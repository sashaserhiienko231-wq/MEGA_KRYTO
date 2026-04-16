using WindowsAdBlocker.Models;

namespace WindowsAdBlocker.Services;

public interface IBlocklistService
{
    Task<IEnumerable<BlockedDomain>> UpdateBlocklistsAsync();
    Task<IEnumerable<BlockedDomain>> GetBlockedDomainsAsync();
    Task<IEnumerable<BlocklistSource>> GetBlocklistSourcesAsync();
    Task<bool> AddBlocklistSourceAsync(BlocklistSource source);
    Task<bool> RemoveBlocklistSourceAsync(string sourceName);
    Task<bool> UpdateBlocklistSourceAsync(BlocklistSource source);
    Task<bool> EnableBlocklistSourceAsync(string sourceName, bool enabled);
    Task<BrowserFilter[]> GetBrowserFiltersAsync();
    Task<BlocklistUpdateResult> CheckForUpdatesAsync();
    Task<BlocklistStatistics> GetStatisticsAsync();
    event EventHandler<BlocklistUpdatedEventArgs>? BlocklistUpdated;
}

public class BlocklistUpdatedEventArgs : EventArgs
{
    public int DomainsAdded { get; set; }
    public int DomainsRemoved { get; set; }
    public int TotalDomains { get; set; }
    public TimeSpan UpdateDuration { get; set; }
    public bool Success { get; set; }
    public string Message { get; set; } = string.Empty;
    public List<string> UpdatedSources { get; set; } = new();
}

public class BlocklistUpdateResult
{
    public bool HasUpdates { get; set; }
    public List<BlocklistSource> UpdatedSources { get; set; } = new();
    public int TotalNewDomains { get; set; }
    public DateTime CheckTime { get; set; }
    public string Message { get; set; } = string.Empty;
}

public class BlocklistStatistics
{
    public int TotalDomains { get; set; }
    public int TotalSources { get; set; }
    public int ActiveSources { get; set; }
    public DateTime LastUpdateTime { get; set; }
    public TimeSpan AverageUpdateTime { get; set; }
    public long TotalSize { get; set; }
    public Dictionary<string, int> DomainsBySource { get; set; } = new();
    public Dictionary<string, int> DomainsByCategory { get; set; } = new();
}
