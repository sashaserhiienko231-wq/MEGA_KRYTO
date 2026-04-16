using Microsoft.Extensions.Configuration;
using Microsoft.Extensions.Logging;
using System.Text.Json;
using WindowsAdBlocker.Models;

namespace WindowsAdBlocker.Services;

public class StatisticsService : IStatisticsService
{
    private readonly ILogger<StatisticsService> _logger;
    private readonly IConfiguration _configuration;
    private readonly string _statisticsPath;
    private readonly List<SystemStatistics> _statisticsHistory;
    private readonly object _lockObject = new();

    public event EventHandler<StatisticsUpdatedEventArgs>? StatisticsUpdated;

    public StatisticsService(ILogger<StatisticsService> logger, IConfiguration configuration)
    {
        _logger = logger;
        _configuration = configuration;
        _statisticsPath = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "WindowsAdBlocker", "statistics");
        _statisticsHistory = new List<SystemStatistics>();
        
        // Ensure directory exists
        Directory.CreateDirectory(_statisticsPath);
        
        // Load existing statistics
        _ = Task.Run(LoadStatisticsAsync);
    }

    public async Task SaveStatisticsAsync(SystemStatistics stats)
    {
        try
        {
            lock (_lockObject)
            {
                _statisticsHistory.Add(stats);
                
                // Keep only last 30 days of statistics
                var cutoffDate = DateTime.UtcNow.AddDays(-30);
                _statisticsHistory.RemoveAll(s => s.Timestamp < cutoffDate);
                
                // Limit to 10000 entries to prevent memory issues
                if (_statisticsHistory.Count > 10000)
                {
                    _statisticsHistory.RemoveRange(0, _statisticsHistory.Count - 10000);
                }
            }

            // Save to file
            var fileName = $"stats_{stats.Timestamp:yyyy-MM-dd}.json";
            var filePath = Path.Combine(_statisticsPath, fileName);
            
            var json = JsonSerializer.Serialize(stats, new JsonSerializerOptions { WriteIndented = true });
            await File.WriteAllTextAsync(filePath, json);

            StatisticsUpdated?.Invoke(this, new StatisticsUpdatedEventArgs
            {
                Statistics = stats,
                Message = "Statistics saved successfully"
            });

            _logger.LogDebug("Statistics saved to {File}", fileName);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to save statistics");
        }
    }

    public async Task<SystemStatistics> GetStatisticsAsync(DateTime? from = null, DateTime? to = null)
    {
        try
        {
            lock (_lockObject)
            {
                var query = _statisticsHistory.AsEnumerable();
                
                if (from.HasValue)
                    query = query.Where(s => s.Timestamp >= from.Value);
                
                if (to.HasValue)
                    query = query.Where(s => s.Timestamp <= to.Value);
                
                return query.OrderByDescending(s => s.Timestamp).FirstOrDefault() ?? new SystemStatistics();
            }
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to get statistics");
            return new SystemStatistics();
        }
    }

    public async Task<IEnumerable<DnsQuery>> GetRecentQueriesAsync(int limit = 100)
    {
        try
        {
            // This would typically come from the DNS service
            // For now, return empty collection
            return Enumerable.Empty<DnsQuery>();
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to get recent queries");
            return Enumerable.Empty<DnsQuery>();
        }
    }

    public async Task<IEnumerable<FirewallRule>> GetTopFirewallRulesAsync(int limit = 10)
    {
        try
        {
            // This would typically come from the firewall service
            // For now, return empty collection
            return Enumerable.Empty<FirewallRule>();
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to get top firewall rules");
            return Enumerable.Empty<FirewallRule>();
        }
    }

    public async Task<OverallStatistics> GetOverallStatisticsAsync()
    {
        try
        {
            lock (_lockObject)
            {
                if (!_statisticsHistory.Any())
                {
                    return new OverallStatistics
                    {
                        StartTime = DateTime.UtcNow
                    };
                }

                var latestStats = _statisticsHistory.LastOrDefault();
                var firstStats = _statisticsHistory.FirstOrDefault();

                var overallStats = new OverallStatistics
                {
                    TotalAdsBlocked = latestStats?.DnsStatistics?.BlockedQueries ?? 0,
                    TotalDomainsBlocked = latestStats?.DnsStatistics?.TotalQueries ?? 0,
                    TotalTrafficSaved = (latestStats?.FirewallStatistics?.TotalBytesBlocked ?? 0) / (1024.0 * 1024.0),
                    StartTime = firstStats?.Timestamp ?? DateTime.UtcNow,
                    AverageBlockRate = CalculateAverageBlockRate(),
                    TopBlockedDomains = GetTopBlockedDomains(),
                    BrowserStats = GetBrowserStatistics()
                };

                if (firstStats != null)
                {
                    overallStats.TotalUptime = DateTime.UtcNow - firstStats.Timestamp;
                }

                return overallStats;
            }
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to get overall statistics");
            return new OverallStatistics { StartTime = DateTime.UtcNow };
        }
    }

    public async Task<bool> ExportStatisticsAsync(string filePath)
    {
        try
        {
            var overallStats = await GetOverallStatisticsAsync();
            var recentQueries = await GetRecentQueriesAsync(1000);
            var topRules = await GetTopFirewallRulesAsync(20);

            var exportData = new
            {
                ExportTime = DateTime.UtcNow,
                OverallStatistics = overallStats,
                RecentQueries = recentQueries.Take(100),
                TopFirewallRules = topRules,
                StatisticsHistory = _statisticsHistory.TakeLast(100)
            };

            var json = JsonSerializer.Serialize(exportData, new JsonSerializerOptions { WriteIndented = true });
            await File.WriteAllTextAsync(filePath, json);

            _logger.LogInformation("Statistics exported to {Path}", filePath);
            return true;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to export statistics to {Path}", filePath);
            return false;
        }
    }

    public async Task<bool> ClearStatisticsAsync()
    {
        try
        {
            lock (_lockObject)
            {
                _statisticsHistory.Clear();
            }

            // Delete all statistics files
            var files = Directory.GetFiles(_statisticsPath, "stats_*.json");
            foreach (var file in files)
            {
                File.Delete(file);
            }

            _logger.LogInformation("Statistics cleared");
            return true;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to clear statistics");
            return false;
        }
    }

    private async Task LoadStatisticsAsync()
    {
        try
        {
            var files = Directory.GetFiles(_statisticsPath, "stats_*.json");
            
            foreach (var file in files)
            {
                try
                {
                    var json = await File.ReadAllTextAsync(file);
                    var stats = JsonSerializer.Deserialize<SystemStatistics>(json);
                    
                    if (stats != null)
                    {
                        lock (_lockObject)
                        {
                            _statisticsHistory.Add(stats);
                        }
                    }
                }
                catch (Exception ex)
                {
                    _logger.LogError(ex, "Failed to load statistics from {File}", file);
                }
            }

            // Sort by timestamp
            lock (_lockObject)
            {
                _statisticsHistory.Sort((a, b) => a.Timestamp.CompareTo(b.Timestamp));
            }

            _logger.LogInformation("Loaded {Count} statistics files", files.Length);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to load statistics");
        }
    }

    private double CalculateAverageBlockRate()
    {
        lock (_lockObject)
        {
            if (!_statisticsHistory.Any())
                return 0;

            return _statisticsHistory
                .Where(s => s.DnsStatistics != null)
                .Average(s => s.DnsStatistics!.BlockRate);
        }
    }

    private Dictionary<string, long> GetTopBlockedDomains()
    {
        // This would typically come from DNS service statistics
        // For now, return empty dictionary
        return new Dictionary<string, long>();
    }

    private Dictionary<BrowserType, long> GetBrowserStatistics()
    {
        var browserStats = new Dictionary<BrowserType, long>();
        
        lock (_lockObject)
        {
            foreach (var stats in _statisticsHistory)
            {
                foreach (var browserStat in stats.BrowserStatistics)
                {
                    if (browserStats.ContainsKey(browserStat.Key))
                    {
                        browserStats[browserStat.Key] += browserStat.Value.BlockedRequests;
                    }
                    else
                    {
                        browserStats[browserStat.Key] = browserStat.Value.BlockedRequests;
                    }
                }
            }
        }

        return browserStats;
    }
}
