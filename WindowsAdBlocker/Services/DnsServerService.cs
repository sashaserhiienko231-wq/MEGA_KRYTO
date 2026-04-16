using ARSoft.Tools.Net;
using ARSoft.Tools.Net.Dns;
using Microsoft.Extensions.Configuration;
using Microsoft.Extensions.Logging;
using System.Collections.Concurrent;
using System.Net;
using System.Net.Sockets;
using System.Text.RegularExpressions;
using WindowsAdBlocker.Models;

namespace WindowsAdBlocker.Services;

public class DnsServerService : IDnsServerService, IDisposable
{
    private readonly ILogger<DnsServerService> _logger;
    private readonly IConfiguration _configuration;
    private readonly ConcurrentDictionary<string, DnsCacheEntry> _dnsCache;
    private readonly ConcurrentDictionary<string, BlockedDomain> _blockedDomains;
    private readonly List<DnsQuery> _recentQueries;
    private readonly Timer _cleanupTimer;
    private DnsServer? _dnsServer;
    private readonly object _lockObject = new();
    private DnsServerStatus _status = DnsServerStatus.Stopped;
    private DateTime _startTime = DateTime.UtcNow;
    private long _totalQueries = 0;
    private long _blockedQueries = 0;
    private long _cachedQueries = 0;
    private readonly TimeSpan _cacheTtl;
    private readonly int _cacheSize;
    private readonly List<string> _upstreamServers;
    private readonly int _port;

    public event EventHandler<DnsQueryEventArgs>? QueryReceived;
    public event EventHandler<DnsServerStatusChangedEventArgs>? StatusChanged;

    public DnsServerService(ILogger<DnsServerService> logger, IConfiguration configuration)
    {
        _logger = logger;
        _configuration = configuration;
        
        _dnsCache = new ConcurrentDictionary<string, DnsCacheEntry>();
        _blockedDomains = new ConcurrentDictionary<string, BlockedDomain>(StringComparer.OrdinalIgnoreCase);
        _recentQueries = new List<DnsQuery>();
        
        _cacheTtl = TimeSpan.FromSeconds(_configuration.GetValue<int>("AdBlocker:DnsServer:CacheTtl", 300));
        _cacheSize = _configuration.GetValue<int>("AdBlocker:DnsServer:CacheSize", 10000);
        _port = _configuration.GetValue<int>("AdBlocker:DnsServer:Port", 53);
        
        var upstreamConfig = _configuration.GetSection("AdBlocker:DnsServer:UpstreamServers").Get<string[]>() ?? new[] { "8.8.8.8", "1.1.1.1" };
        _upstreamServers = upstreamConfig.ToList();
        
        // Start cleanup timer
        _cleanupTimer = new Timer(CleanupCache, null, TimeSpan.FromMinutes(5), TimeSpan.FromMinutes(5));
    }

    public async Task<bool> StartAsync()
    {
        try
        {
            if (_status == DnsServerStatus.Running)
            {
                _logger.LogWarning("DNS server is already running");
                return true;
            }

            SetStatus(DnsServerStatus.Starting);

            // Check if port is available
            if (!IsPortAvailable(_port))
            {
                _logger.LogError("Port {Port} is already in use", _port);
                SetStatus(DnsServerStatus.Error);
                return false;
            }

            // Create DNS server
            _dnsServer = new DnsServer(IPAddress.Any, _port);
            _dnsServer.QueryReceived += OnQueryReceived;

            // Start server
            await Task.Run(() => _dnsServer.Start());
            
            _startTime = DateTime.UtcNow;
            SetStatus(DnsServerStatus.Running);
            
            _logger.LogInformation("DNS server started on port {Port}", _port);
            return true;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to start DNS server");
            SetStatus(DnsServerStatus.Error);
            return false;
        }
    }

    public async Task<bool> StopAsync()
    {
        try
        {
            if (_status != DnsServerStatus.Running)
            {
                _logger.LogWarning("DNS server is not running");
                return true;
            }

            SetStatus(DnsServerStatus.Stopping);

            if (_dnsServer != null)
            {
                _dnsServer.Stop();
                _dnsServer.Dispose();
                _dnsServer = null;
            }

            SetStatus(DnsServerStatus.Stopped);
            _logger.LogInformation("DNS server stopped");
            return true;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to stop DNS server");
            SetStatus(DnsServerStatus.Error);
            return false;
        }
    }

    public async Task<bool> IsRunningAsync()
    {
        return _status == DnsServerStatus.Running;
    }

    public async Task<DnsServerStatus> GetStatusAsync()
    {
        return _status;
    }

    public async Task<IEnumerable<DnsQuery>> GetRecentQueriesAsync()
    {
        lock (_lockObject)
        {
            return _recentQueries.TakeLast(1000).ToList();
        }
    }

    public async Task<bool> UpdateBlocklistAsync(IEnumerable<BlockedDomain> domains)
    {
        try
        {
            _blockedDomains.Clear();
            foreach (var domain in domains.Where(d => d.IsEnabled))
            {
                _blockedDomains.TryAdd(domain.Domain, domain);
            }

            _logger.LogInformation("Updated DNS blocklist with {Count} domains", _blockedDomains.Count);
            return true;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to update DNS blocklist");
            return false;
        }
    }

    public async Task<DnsStatistics> GetStatisticsAsync()
    {
        return new DnsStatistics
        {
            TotalQueries = _totalQueries,
            BlockedQueries = _blockedQueries,
            CachedQueries = _cachedQueries,
            StartTime = _startTime,
            AverageResponseTime = CalculateAverageResponseTime()
        };
    }

    private async void OnQueryReceived(object? sender, QueryReceivedEventArgs e)
    {
        var stopwatch = System.Diagnostics.Stopwatch.StartNew();
        Interlocked.Increment(ref _totalQueries);

        try
        {
            var clientIP = e.RemoteEndpoint?.Address?.ToString() ?? "Unknown";
            var query = e.Query;
            
            if (query?.Questions == null || query.Questions.Count == 0)
            {
                await SendResponse(e, null);
                return;
            }

            var question = query.Questions[0];
            var domain = question.Name?.ToString() ?? string.Empty;
            
            // Check if domain is blocked
            var isBlocked = await IsDomainBlocked(domain);
            var blockedReason = isBlocked ? GetBlockedReason(domain) : null;

            // Record query
            var dnsQuery = new DnsQuery
            {
                Domain = domain,
                ClientIP = clientIP,
                Type = (QueryType)question.RecordType,
                IsBlocked = isBlocked,
                BlockedReason = blockedReason,
                Timestamp = DateTime.UtcNow
            };

            RecordQuery(dnsQuery);
            QueryReceived?.Invoke(this, new DnsQueryEventArgs
            {
                Domain = domain,
                ClientIP = clientIP,
                Type = (QueryType)question.RecordType,
                IsBlocked = isBlocked,
                BlockedReason = blockedReason
            });

            DnsMessage? response;
            
            if (isBlocked)
            {
                Interlocked.Increment(ref _blockedQueries);
                response = CreateBlockedResponse(question);
            }
            else
            {
                response = await ResolveFromCacheOrUpstream(question);
            }

            stopwatch.Stop();
            dnsQuery.ResponseTime = stopwatch.Elapsed;

            await SendResponse(e, response);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error processing DNS query");
            await SendResponse(e, null);
        }
    }

    private async Task<DnsMessage?> ResolveFromCacheOrUpstream(DnsQuestion question)
    {
        var domain = question.Name?.ToString() ?? string.Empty;
        var cacheKey = $"{domain}:{question.RecordType}";

        // Check cache first
        if (_dnsCache.TryGetValue(cacheKey, out var cachedEntry))
        {
            if (DateTime.UtcNow - cachedEntry.Timestamp < _cacheTtl)
            {
                Interlocked.Increment(ref _cachedQueries);
                return cachedEntry.Response;
            }
            else
            {
                _dnsCache.TryRemove(cacheKey, out _);
            }
        }

        // Resolve from upstream
        var response = await ResolveFromUpstream(question);
        
        // Cache the response
        if (response != null && _dnsCache.Count < _cacheSize)
        {
            _dnsCache.TryAdd(cacheKey, new DnsCacheEntry
            {
                Response = response,
                Timestamp = DateTime.UtcNow
            });
        }

        return response;
    }

    private async Task<DnsMessage?> ResolveFromUpstream(DnsQuestion question)
    {
        foreach (var upstream in _upstreamServers)
        {
            try
            {
                var client = new DnsClient(IPAddress.Parse(upstream), 5000);
                var response = await client.ResolveAsync(question.Name, question.RecordClass, question.RecordType);
                
                if (response != null)
                {
                    return response;
                }
            }
            catch (Exception ex)
            {
                _logger.LogWarning(ex, "Failed to resolve {Domain} using upstream {Upstream}", question.Name, upstream);
            }
        }

        return null;
    }

    private async Task<bool> IsDomainBlocked(string domain)
    {
        // Check exact match
        if (_blockedDomains.ContainsKey(domain))
        {
            return true;
        }

        // Check subdomains
        var parts = domain.Split('.');
        for (int i = 1; i < parts.Length; i++)
        {
            var subdomain = string.Join('.', parts, i, parts.Length - i);
            if (_blockedDomains.ContainsKey(subdomain))
            {
                return true;
            }
        }

        // Check wildcard patterns
        foreach (var blockedDomain in _blockedDomains.Keys)
        {
            if (blockedDomain.StartsWith("*."))
            {
                var pattern = blockedDomain.Substring(2);
                if (domain.EndsWith(pattern, StringComparison.OrdinalIgnoreCase))
                {
                    return true;
                }
            }
        }

        return false;
    }

    private string? GetBlockedReason(string domain)
    {
        if (_blockedDomains.TryGetValue(domain, out var blockedDomain))
        {
            return $"Blocked by {blockedDomain.Source}";
        }

        // Check subdomains
        var parts = domain.Split('.');
        for (int i = 1; i < parts.Length; i++)
        {
            var subdomain = string.Join('.', parts, i, parts.Length - i);
            if (_blockedDomains.TryGetValue(subdomain, out var subdomainEntry))
            {
                return $"Blocked by {subdomainEntry.Source} (subdomain)";
            }
        }

        return null;
    }

    private DnsMessage CreateBlockedResponse(DnsQuestion question)
    {
        var response = new DnsMessage
        {
            TransactionId = question.TransactionId,
            IsResponse = true,
            IsRecursionAvailable = true,
            IsRecursionDesired = true,
            ResponseCode = DnsResponseCode.NoError
        };

        // Add blocked IP address based on query type
        switch (question.RecordType)
        {
            case RecordType.A:
                response.AnswerRecords.Add(new ARecord(question.Name, TimeSpan.FromMinutes(5), IPAddress.Parse("0.0.0.0")));
                break;
            case RecordType.Aaaa:
                response.AnswerRecords.Add(new AaaaRecord(question.Name, TimeSpan.FromMinutes(5), IPAddress.Parse("::1")));
                break;
            default:
                // For other record types, return empty response
                break;
        }

        response.Questions.Add(question);
        return response;
    }

    private async Task SendResponse(QueryReceivedEventArgs e, DnsMessage? response)
    {
        try
        {
            if (response != null)
            {
                await e.ResponseAsync(response);
            }
            else
            {
                // Send server failure response
                var errorResponse = new DnsMessage
                {
                    TransactionId = e.Query?.TransactionId ?? 0,
                    IsResponse = true,
                    ResponseCode = DnsResponseCode.ServerFailure
                };
                
                if (e.Query?.Questions != null)
                {
                    errorResponse.Questions.AddRange(e.Query.Questions);
                }

                await e.ResponseAsync(errorResponse);
            }
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to send DNS response");
        }
    }

    private void RecordQuery(DnsQuery query)
    {
        lock (_lockObject)
        {
            _recentQueries.Add(query);
            
            // Keep only last 10000 queries
            if (_recentQueries.Count > 10000)
            {
                _recentQueries.RemoveAt(0);
            }
        }
    }

    private void CleanupCache(object? state)
    {
        try
        {
            var now = DateTime.UtcNow;
            var keysToRemove = new List<string>();

            foreach (var kvp in _dnsCache)
            {
                if (now - kvp.Value.Timestamp > _cacheTtl)
                {
                    keysToRemove.Add(kvp.Key);
                }
            }

            foreach (var key in keysToRemove)
            {
                _dnsCache.TryRemove(key, out _);
            }

            // Limit cache size
            if (_dnsCache.Count > _cacheSize)
            {
                var excess = _dnsCache.Count - _cacheSize;
                var keys = _dnsCache.Keys.Take(excess).ToList();
                foreach (var key in keys)
                {
                    _dnsCache.TryRemove(key, out _);
                }
            }

            _logger.LogDebug("DNS cache cleanup completed. Removed {Count} entries", keysToRemove.Count);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error during DNS cache cleanup");
        }
    }

    private bool IsPortAvailable(int port)
    {
        try
        {
            using var socket = new Socket(AddressFamily.InterNetwork, SocketType.Dgram, ProtocolType.Udp);
            socket.Bind(new IPEndPoint(IPAddress.Any, port));
            return true;
        }
        catch
        {
            return false;
        }
    }

    private void SetStatus(DnsServerStatus status)
    {
        var oldStatus = _status;
        _status = status;
        
        if (oldStatus != status)
        {
            _logger.LogInformation("DNS server status changed from {Old} to {New}", oldStatus, status);
            StatusChanged?.Invoke(this, new DnsServerStatusChangedEventArgs
            {
                Status = status,
                Message = $"DNS server status: {status}"
            });
        }
    }

    private TimeSpan CalculateAverageResponseTime()
    {
        lock (_lockObject)
        {
            if (_recentQueries.Count == 0)
            {
                return TimeSpan.Zero;
            }

            var total = _recentQueries.Sum(q => q.ResponseTime.TotalMilliseconds);
            return TimeSpan.FromMilliseconds(total / _recentQueries.Count);
        }
    }

    public void Dispose()
    {
        _cleanupTimer?.Dispose();
        _dnsServer?.Dispose();
    }

    private class DnsCacheEntry
    {
        public DnsMessage Response { get; set; } = null!;
        public DateTime Timestamp { get; set; }
    }
}
