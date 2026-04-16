using Microsoft.Extensions.Configuration;
using Microsoft.Extensions.Logging;
using System.Net.Http;
using System.Security.Cryptography;
using System.Text.Json;
using System.Text.RegularExpressions;
using WindowsAdBlocker.Models;

namespace WindowsAdBlocker.Services;

public class BlocklistService : IBlocklistService
{
    private readonly ILogger<BlocklistService> _logger;
    private readonly IConfiguration _configuration;
    private readonly HttpClient _httpClient;
    private readonly Dictionary<string, BlocklistSource> _blocklistSources;
    private readonly Dictionary<string, BlockedDomain> _blockedDomains;
    private readonly object _lockObject = new();

    public event EventHandler<BlocklistUpdatedEventArgs>? BlocklistUpdated;

    public BlocklistService(ILogger<BlocklistService> logger, IConfiguration configuration)
    {
        _logger = logger;
        _configuration = configuration;
        _httpClient = new HttpClient { Timeout = TimeSpan.FromMinutes(5) };
        _blocklistSources = new Dictionary<string, BlocklistSource>();
        _blockedDomains = new Dictionary<string, BlockedDomain>(StringComparer.OrdinalIgnoreCase);
        
        InitializeDefaultSources();
    }

    public async Task<IEnumerable<BlockedDomain>> UpdateBlocklistsAsync()
    {
        var stopwatch = System.Diagnostics.Stopwatch.StartNew();
        var result = new BlocklistUpdatedEventArgs();
        
        try
        {
            _logger.LogInformation("Starting blocklist update");

            var enabledSources = _blocklistSources.Values.Where(s => s.IsEnabled).ToList();
            var allDomains = new HashSet<string>(StringComparer.OrdinalIgnoreCase);

            foreach (var source in enabledSources)
            {
                try
                {
                    _logger.LogInformation("Updating blocklist source: {Source}", source.Name);
                    
                    var domains = await UpdateSingleSourceAsync(source);
                    allDomains.UnionWith(domains.Select(d => d.Domain));
                    
                    result.UpdatedSources.Add(source.Name);
                    _logger.LogInformation("Updated {Source}: {Count} domains", source.Name, domains.Count);
                }
                catch (Exception ex)
                {
                    _logger.LogError(ex, "Failed to update blocklist source: {Source}", source.Name);
                }
            }

            // Update blocked domains dictionary
            lock (_lockObject)
            {
                var oldCount = _blockedDomains.Count;
                _blockedDomains.Clear();
                
                foreach (var domain in allDomains)
                {
                    _blockedDomains[domain] = new BlockedDomain
                    {
                        Domain = domain,
                        Source = "Blocklist",
                        IsEnabled = true,
                        AddedDate = DateTime.UtcNow
                    };
                }
                
                result.DomainsAdded = _blockedDomains.Count - oldCount;
                result.TotalDomains = _blockedDomains.Count;
            }

            stopwatch.Stop();
            result.UpdateDuration = stopwatch.Elapsed;
            result.Success = true;
            result.Message = $"Successfully updated {result.UpdatedSources.Count} sources with {result.TotalDomains} domains";

            _logger.LogInformation("Blocklist update completed: {Count} domains in {Duration}", result.TotalDomains, result.UpdateDuration);
            
            BlocklistUpdated?.Invoke(this, result);
            return _blockedDomains.Values;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Blocklist update failed");
            
            stopwatch.Stop();
            result.UpdateDuration = stopwatch.Elapsed;
            result.Success = false;
            result.Message = $"Update failed: {ex.Message}";
            
            BlocklistUpdated?.Invoke(this, result);
            return Enumerable.Empty<BlockedDomain>();
        }
    }

    public async Task<IEnumerable<BlockedDomain>> GetBlockedDomainsAsync()
    {
        lock (_lockObject)
        {
            return _blockedDomains.Values.ToList();
        }
    }

    public async Task<IEnumerable<BlocklistSource>> GetBlocklistSourcesAsync()
    {
        return _blocklistSources.Values.ToList();
    }

    public async Task<bool> AddBlocklistSourceAsync(BlocklistSource source)
    {
        try
        {
            if (string.IsNullOrWhiteSpace(source.Name) || string.IsNullOrWhiteSpace(source.Url))
            {
                return false;
            }

            lock (_lockObject)
            {
                _blocklistSources[source.Name] = source;
            }

            _logger.LogInformation("Added blocklist source: {Source}", source.Name);
            return true;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to add blocklist source: {Source}", source.Name);
            return false;
        }
    }

    public async Task<bool> RemoveBlocklistSourceAsync(string sourceName)
    {
        try
        {
            lock (_lockObject)
            {
                if (_blocklistSources.Remove(sourceName))
                {
                    _logger.LogInformation("Removed blocklist source: {Source}", sourceName);
                    return true;
                }
            }
            return false;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to remove blocklist source: {Source}", sourceName);
            return false;
        }
    }

    public async Task<bool> UpdateBlocklistSourceAsync(BlocklistSource source)
    {
        try
        {
            lock (_lockObject)
            {
                _blocklistSources[source.Name] = source;
            }

            _logger.LogInformation("Updated blocklist source: {Source}", source.Name);
            return true;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to update blocklist source: {Source}", source.Name);
            return false;
        }
    }

    public async Task<bool> EnableBlocklistSourceAsync(string sourceName, bool enabled)
    {
        try
        {
            lock (_lockObject)
            {
                if (_blocklistSources.TryGetValue(sourceName, out var source))
                {
                    source.IsEnabled = enabled;
                    _logger.LogInformation("{Action} blocklist source: {Source}", enabled ? "Enabled" : "Disabled", sourceName);
                    return true;
                }
            }
            return false;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to enable/disable blocklist source: {Source}", sourceName);
            return false;
        }
    }

    public async Task<BrowserFilter[]> GetBrowserFiltersAsync()
    {
        try
        {
            var filters = new List<BrowserFilter>();

            // CSS filters for common ad elements
            filters.Add(new BrowserFilter
            {
                Id = "common-ads-css",
                Name = "Common Ad Elements",
                Type = FilterType.CSS,
                Content = GetCommonAdCSS(),
                IsEnabled = true,
                Priority = 1,
                Description = "Blocks common ad containers and elements"
            });

            // JavaScript filters
            filters.Add(new BrowserFilter
            {
                Id = "ad-blocker-js",
                Name = "Ad Blocker Script",
                Type = FilterType.JavaScript,
                Content = GetAdBlockerScript(),
                IsEnabled = true,
                Priority = 2,
                Description = "JavaScript code to block ads dynamically"
            });

            return filters.ToArray();
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to generate browser filters");
            return Array.Empty<BrowserFilter>();
        }
    }

    public async Task<BlocklistUpdateResult> CheckForUpdatesAsync()
    {
        try
        {
            var result = new BlocklistUpdateResult
            {
                CheckTime = DateTime.UtcNow
            };

            var enabledSources = _blocklistSources.Values.Where(s => s.IsEnabled).ToList();

            foreach (var source in enabledSources)
            {
                try
                {
                    var hasUpdate = await CheckSourceForUpdatesAsync(source);
                    if (hasUpdate)
                    {
                        result.UpdatedSources.Add(source);
                        result.HasUpdates = true;
                    }
                }
                catch (Exception ex)
                {
                    _logger.LogError(ex, "Failed to check for updates for source: {Source}", source.Name);
                }
            }

            result.Message = result.HasUpdates 
                ? $"Updates available for {result.UpdatedSources.Count} sources"
                : "No updates available";

            return result;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to check for updates");
            return new BlocklistUpdateResult
            {
                Message = $"Check failed: {ex.Message}"
            };
        }
    }

    public async Task<BlocklistStatistics> GetStatisticsAsync()
    {
        try
        {
            lock (_lockObject)
            {
                var stats = new BlocklistStatistics
                {
                    TotalDomains = _blockedDomains.Count,
                    TotalSources = _blocklistSources.Count,
                    ActiveSources = _blocklistSources.Values.Count(s => s.IsEnabled),
                    LastUpdateTime = DateTime.UtcNow
                };

                // Calculate domains by source
                foreach (var source in _blocklistSources.Values)
                {
                    stats.DomainsBySource[source.Name] = source.EntriesCount;
                }

                // Calculate domains by category
                stats.DomainsByCategory["Advertisement"] = _blockedDomains.Values.Count(d => d.Category == "Advertisement");
                stats.DomainsByCategory["Tracking"] = _blockedDomains.Values.Count(d => d.Category == "Tracking");
                stats.DomainsByCategory["Malware"] = _blockedDomains.Values.Count(d => d.Category == "Malware");
                stats.DomainsByCategory["Other"] = _blockedDomains.Values.Count(d => d.Category == "Other");

                return stats;
            }
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to get blocklist statistics");
            return new BlocklistStatistics();
        }
    }

    private void InitializeDefaultSources()
    {
        var sourcesConfig = _configuration.GetSection("AdBlocker:Blocklists:Sources").Get<List<BlocklistSource>>();
        
        if (sourcesConfig != null)
        {
            foreach (var source in sourcesConfig)
            {
                _blocklistSources[source.Name] = source;
            }
        }
        else
        {
            // Add default sources if configuration is missing
            AddDefaultSources();
        }
    }

    private void AddDefaultSources()
    {
        var defaultSources = new[]
        {
            new BlocklistSource
            {
                Name = "EasyList",
                Url = "https://easylist.to/easylist/easylist.txt",
                IsEnabled = true,
                Type = "Adblock",
                Description = "Primary ad blocking list"
            },
            new BlocklistSource
            {
                Name = "EasyPrivacy",
                Url = "https://easylist.to/easylist/easyprivacy.txt",
                IsEnabled = true,
                Type = "Adblock",
                Description = "Privacy protection list"
            },
            new BlocklistSource
            {
                Name = "OISD Full",
                Url = "https://big.oisd.nl/domainswild",
                IsEnabled = true,
                Type = "Domains",
                Description = "Comprehensive domain blocking"
            },
            new BlocklistSource
            {
                Name = "StevenBlack",
                Url = "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts",
                IsEnabled = true,
                Type = "Hosts",
                Description = "Unified hosts file"
            }
        };

        foreach (var source in defaultSources)
        {
            _blocklistSources[source.Name] = source;
        }
    }

    private async Task<IEnumerable<BlockedDomain>> UpdateSingleSourceAsync(BlocklistSource source)
    {
        try
        {
            var response = await _httpClient.GetAsync(source.Url);
            response.EnsureSuccessStatusCode();

            var content = await response.Content.ReadAsStringAsync();
            var checksum = CalculateChecksum(content);

            // Check if content has changed
            if (source.Checksum == checksum && source.LastUpdated > DateTime.UtcNow.AddHours(-1))
            {
                _logger.LogInformation("Source {Source} is up to date", source.Name);
                return Enumerable.Empty<BlockedDomain>();
            }

            var domains = ParseBlocklistContent(content, source.Type);
            
            // Update source info
            source.LastUpdated = DateTime.UtcNow;
            source.EntriesCount = domains.Count();
            source.FileSize = content.Length;
            source.Checksum = checksum;

            return domains;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to update source: {Source}", source.Name);
            throw;
        }
    }

    private async Task<bool> CheckSourceForUpdatesAsync(BlocklistSource source)
    {
        try
        {
            var response = await _httpClient.GetAsync(source.Url);
            response.EnsureSuccessStatusCode();

            var content = await response.Content.ReadAsStringAsync();
            var checksum = CalculateChecksum(content);

            return source.Checksum != checksum;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to check source for updates: {Source}", source.Name);
            return false;
        }
    }

    private IEnumerable<BlockedDomain> ParseBlocklistContent(string content, string type)
    {
        var domains = new List<BlockedDomain>();

        try
        {
            switch (type.ToLowerInvariant())
            {
                case "hosts":
                    domains.AddRange(ParseHostsFormat(content));
                    break;
                case "domains":
                    domains.AddRange(ParseDomainsFormat(content));
                    break;
                case "adblock":
                    domains.AddRange(ParseAdblockFormat(content));
                    break;
                default:
                    _logger.LogWarning("Unknown blocklist type: {Type}", type);
                    break;
            }
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to parse blocklist content of type: {Type}", type);
        }

        return domains;
    }

    private IEnumerable<BlockedDomain> ParseHostsFormat(string content)
    {
        var domains = new List<BlockedDomain>();
        var lines = content.Split('\n', StringSplitOptions.RemoveEmptyEntries);

        foreach (var line in lines)
        {
            var trimmedLine = line.Trim();
            
            // Skip comments and empty lines
            if (trimmedLine.StartsWith("#") || string.IsNullOrWhiteSpace(trimmedLine))
                continue;

            // Parse hosts file format: IP_ADDRESS domain
            var parts = trimmedLine.Split(new[] { ' ', '\t' }, StringSplitOptions.RemoveEmptyEntries);
            if (parts.Length >= 2)
            {
                var domain = parts[1];
                
                // Skip localhost and invalid entries
                if (IsValidDomain(domain))
                {
                    domains.Add(new BlockedDomain
                    {
                        Domain = domain,
                        Source = "Hosts",
                        Category = "Advertisement"
                    });
                }
            }
        }

        return domains;
    }

    private IEnumerable<BlockedDomain> ParseDomainsFormat(string content)
    {
        var domains = new List<BlockedDomain>();
        var lines = content.Split('\n', StringSplitOptions.RemoveEmptyEntries);

        foreach (var line in lines)
        {
            var domain = line.Trim();
            
            // Skip comments and empty lines
            if (domain.StartsWith("#") || string.IsNullOrWhiteSpace(domain))
                continue;

            if (IsValidDomain(domain))
            {
                domains.Add(new BlockedDomain
                {
                    Domain = domain,
                    Source = "Domains",
                    Category = "Advertisement"
                });
            }
        }

        return domains;
    }

    private IEnumerable<BlockedDomain> ParseAdblockFormat(string content)
    {
        var domains = new List<BlockedDomain>();
        var lines = content.Split('\n', StringSplitOptions.RemoveEmptyEntries);

        foreach (var line in lines)
        {
            var trimmedLine = line.Trim();
            
            // Skip comments and empty lines
            if (trimmedLine.StartsWith("!") || trimmedLine.StartsWith("[") || string.IsNullOrWhiteSpace(trimmedLine))
                continue;

            // Parse AdBlock filter format
            if (trimmedLine.StartsWith("||") && trimmedLine.EndsWith("^"))
            {
                // Domain blocking rule: ||domain.com^
                var domain = trimmedLine.Substring(2, trimmedLine.Length - 3);
                if (IsValidDomain(domain))
                {
                    domains.Add(new BlockedDomain
                    {
                        Domain = domain,
                        Source = "Adblock",
                        Category = "Advertisement"
                    });
                }
            }
            else if (trimmedLine.Contains("##"))
            {
                // CSS rule - extract domain if possible
                // This is a simplified implementation
                continue;
            }
        }

        return domains;
    }

    private bool IsValidDomain(string domain)
    {
        if (string.IsNullOrWhiteSpace(domain))
            return false;

        // Basic domain validation
        var domainRegex = new Regex(@"^[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$");
        return domainRegex.IsMatch(domain) && !domain.StartsWith(".") && !domain.EndsWith(".");
    }

    private string CalculateChecksum(string content)
    {
        using var sha256 = SHA256.Create();
        var bytes = System.Text.Encoding.UTF8.GetBytes(content);
        var hash = sha256.ComputeHash(bytes);
        return Convert.ToHexString(hash).ToLowerInvariant();
    }

    private string GetCommonAdCSS()
    {
        return @"
/* Common ad blocking CSS */
.ad, .ads, .advertisement, .ad-container, .ad-wrapper {
    display: none !important;
    visibility: hidden !important;
}

[data-ad], [data-adunit], [data-advertising] {
    display: none !important;
    visibility: hidden !important;
}

iframe[src*=""doubleclick""], iframe[src*=""googlesyndication""] {
    display: none !important;
    visibility: hidden !important;
}

div[id*=""ad""]:not([id*=""admin""]):not([id*=""dad""]):not([id*=""read""]):not([id*=""load""]):not([id*=""ready""]),
div[class*=""ad""]:not([class*=""admin""]):not([class*=""dad""]):not([class*=""read""]):not([class*=""load""]):not([class*=""ready""]) {
    display: none !important;
    visibility: hidden !important;
}
";
    }

    private string GetAdBlockerScript()
    {
        return @"
// Windows AdBlocker JavaScript
(function() {
    'use strict';
    
    // Block common ad elements
    const adSelectors = [
        '.ad', '.ads', '.advertisement', '.ad-container', '.ad-wrapper',
        '[data-ad]', '[data-adunit]', '[data-advertising]',
        'iframe[src*=""doubleclick""]', 'iframe[src*=""googlesyndication""]',
        'div[id*=""ad""]', 'div[class*=""ad""]', 'div[class*=""ads""]'
    ];
    
    // Remove ads
    function removeAds() {
        adSelectors.forEach(selector => {
            const elements = document.querySelectorAll(selector);
            elements.forEach(element => element.remove());
        });
    }
    
    // Block network requests
    const originalFetch = window.fetch;
    window.fetch = function(...args) {
        const url = args[0];
        if (typeof url === 'string' && isAdDomain(url)) {
            return Promise.reject(new Error('Blocked by AdBlocker'));
        }
        return originalFetch.apply(this, args);
    };
    
    function isAdDomain(url) {
        const adDomains = ['doubleclick.net', 'googlesyndication.com', 'google-analytics.com'];
        return adDomains.some(domain => url.includes(domain));
    }
    
    // Run immediately and on DOM changes
    removeAds();
    
    const observer = new MutationObserver(removeAds);
    observer.observe(document.body, { childList: true, subtree: true });
    
    console.log('Windows AdBlocker script loaded');
})();
";
    }
}
