using WindowsAdBlocker.Models;

namespace WindowsAdBlocker.Services;

public interface IBrowserService
{
    Task<bool> InitializeAsync();
    Task<bool> InjectIntoBrowserAsync(BrowserType browserType);
    Task<bool> RemoveFromBrowserAsync(BrowserType browserType);
    Task<bool> UpdateFiltersAsync(BrowserType browserType, IEnumerable<BrowserFilter> filters);
    Task<IEnumerable<BrowserInfo>> GetInstalledBrowsersAsync();
    Task<BrowserStatus> GetBrowserStatusAsync(BrowserType browserType);
    Task<BrowserStatistics> GetStatisticsAsync(BrowserType browserType);
    Task<bool> EnableBrowserIntegrationAsync(BrowserType browserType);
    Task<bool> DisableBrowserIntegrationAsync(BrowserType browserType);
    event EventHandler<BrowserIntegrationEventArgs>? IntegrationStatusChanged;
    event EventHandler<BrowserFilterEventArgs>? FilterUpdated;
}

public class BrowserIntegrationEventArgs : EventArgs
{
    public BrowserType BrowserType { get; set; }
    public bool IsIntegrated { get; set; }
    public string Message { get; set; } = string.Empty;
}

public class BrowserFilterEventArgs : EventArgs
{
    public BrowserType BrowserType { get; set; }
    public int FiltersUpdated { get; set; }
    public string Message { get; set; } = string.Empty;
}

public enum BrowserType
{
    Chrome,
    Edge,
    Firefox,
    Opera,
    Safari,
    Unknown
}

public enum BrowserStatus
{
    NotInstalled,
    NotRunning,
    Running,
    Integrated,
    Error
}

public class BrowserInfo
{
    public BrowserType Type { get; set; }
    public string Name { get; set; } = string.Empty;
    public string Version { get; set; } = string.Empty;
    public string ExecutablePath { get; set; } = string.Empty;
    public string ProfilePath { get; set; } = string.Empty;
    public bool IsRunning { get; set; }
    public bool IsIntegrated { get; set; }
    public DateTime LastDetected { get; set; } = DateTime.UtcNow;
    public List<string> InstalledExtensions { get; set; } = new();
}

public class BrowserFilter
{
    public string Id { get; set; } = string.Empty;
    public string Name { get; set; } = string.Empty;
    public string Content { get; set; } = string.Empty;
    public FilterType Type { get; set; }
    public bool IsEnabled { get; set; } = true;
    public DateTime LastUpdated { get; set; } = DateTime.UtcNow;
    public string? Description { get; set; }
    public int Priority { get; set; } = 0;
    public List<string> Domains { get; set; } = new();
    public List<string> Selectors { get; set; } = new();
}

public enum FilterType
{
    CSS,
    JavaScript,
    HTML,
    URL,
    Cookie
}

public class BrowserStatistics
{
    public BrowserType BrowserType { get; set; }
    public long TotalRequests { get; set; }
    public long BlockedRequests { get; set; }
    public long BlockedElements { get; set; }
    public double BlockRate => TotalRequests > 0 ? (double)BlockedRequests / TotalRequests * 100 : 0;
    public DateTime IntegrationTime { get; set; }
    public TimeSpan Uptime => DateTime.UtcNow - IntegrationTime;
    public Dictionary<string, long> BlockedByDomain { get; set; } = new();
    public Dictionary<string, long> BlockedByType { get; set; } = new();
    public List<string> TopBlockedPages { get; set; } = new();
}
