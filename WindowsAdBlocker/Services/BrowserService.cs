using Microsoft.Extensions.Configuration;
using Microsoft.Extensions.Logging;
using Microsoft.Win32;
using System.Diagnostics;
using System.IO;
using System.Text.Json;
using System.Text.RegularExpressions;
using WindowsAdBlocker.Models;

namespace WindowsAdBlocker.Services;

public class BrowserService : IBrowserService
{
    private readonly ILogger<BrowserService> _logger;
    private readonly IConfiguration _configuration;
    private readonly Dictionary<BrowserType, BrowserInfo> _installedBrowsers;
    private readonly Dictionary<BrowserType, BrowserStatistics> _statistics;
    private readonly object _lockObject = new();

    public event EventHandler<BrowserIntegrationEventArgs>? IntegrationStatusChanged;
    public event EventHandler<BrowserFilterEventArgs>? FilterUpdated;

    public BrowserService(ILogger<BrowserService> logger, IConfiguration configuration)
    {
        _logger = logger;
        _configuration = configuration;
        _installedBrowsers = new Dictionary<BrowserType, BrowserInfo>();
        _statistics = new Dictionary<BrowserType, BrowserStatistics>();
    }

    public async Task<bool> InitializeAsync()
    {
        try
        {
            _logger.LogInformation("Initializing browser service");
            
            // Detect installed browsers
            await DetectInstalledBrowsersAsync();
            
            // Initialize statistics for detected browsers
            foreach (var browser in _installedBrowsers.Keys)
            {
                _statistics[browser] = new BrowserStatistics
                {
                    BrowserType = browser,
                    IntegrationTime = DateTime.UtcNow
                };
            }
            
            _logger.LogInformation("Browser service initialized with {Count} browsers", _installedBrowsers.Count);
            return true;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to initialize browser service");
            return false;
        }
    }

    public async Task<bool> InjectIntoBrowserAsync(BrowserType browserType)
    {
        try
        {
            if (!_installedBrowsers.ContainsKey(browserType))
            {
                _logger.LogWarning("Browser {BrowserType} not found", browserType);
                return false;
            }

            var browserInfo = _installedBrowsers[browserType];
            
            switch (browserType)
            {
                case BrowserType.Chrome:
                    return await InjectIntoChromeAsync(browserInfo);
                case BrowserType.Edge:
                    return await InjectIntoEdgeAsync(browserInfo);
                case BrowserType.Firefox:
                    return await InjectIntoFirefoxAsync(browserInfo);
                default:
                    _logger.LogWarning("Browser {BrowserType} not supported", browserType);
                    return false;
            }
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to inject into browser {BrowserType}", browserType);
            return false;
        }
    }

    public async Task<bool> RemoveFromBrowserAsync(BrowserType browserType)
    {
        try
        {
            if (!_installedBrowsers.ContainsKey(browserType))
            {
                return false;
            }

            var browserInfo = _installedBrowsers[browserType];
            
            switch (browserType)
            {
                case BrowserType.Chrome:
                    return await RemoveFromChromeAsync(browserInfo);
                case BrowserType.Edge:
                    return await RemoveFromEdgeAsync(browserInfo);
                case BrowserType.Firefox:
                    return await RemoveFromFirefoxAsync(browserInfo);
                default:
                    return false;
            }
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to remove from browser {BrowserType}", browserType);
            return false;
        }
    }

    public async Task<bool> UpdateFiltersAsync(BrowserType browserType, IEnumerable<BrowserFilter> filters)
    {
        try
        {
            if (!_installedBrowsers.ContainsKey(browserType))
            {
                return false;
            }

            var browserInfo = _installedBrowsers[browserType];
            
            switch (browserType)
            {
                case BrowserType.Chrome:
                    return await UpdateChromeFiltersAsync(browserInfo, filters);
                case BrowserType.Edge:
                    return await UpdateEdgeFiltersAsync(browserInfo, filters);
                case BrowserType.Firefox:
                    return await UpdateFirefoxFiltersAsync(browserInfo, filters);
                default:
                    return false;
            }
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to update filters for browser {BrowserType}", browserType);
            return false;
        }
    }

    public async Task<IEnumerable<BrowserInfo>> GetInstalledBrowsersAsync()
    {
        // Refresh browser status
        await RefreshBrowserStatusAsync();
        return _installedBrowsers.Values;
    }

    public async Task<BrowserStatus> GetBrowserStatusAsync(BrowserType browserType)
    {
        if (!_installedBrowsers.ContainsKey(browserType))
        {
            return BrowserStatus.NotInstalled;
        }

        var browserInfo = _installedBrowsers[browserType];
        
        if (!browserInfo.IsRunning)
        {
            return BrowserStatus.NotRunning;
        }

        if (browserInfo.IsIntegrated)
        {
            return BrowserStatus.Integrated;
        }

        return BrowserStatus.Running;
    }

    public async Task<BrowserStatistics> GetStatisticsAsync(BrowserType browserType)
    {
        return _statistics.TryGetValue(browserType, out var stats) ? stats : new BrowserStatistics { BrowserType = browserType };
    }

    public async Task<bool> EnableBrowserIntegrationAsync(BrowserType browserType)
    {
        return await InjectIntoBrowserAsync(browserType);
    }

    public async Task<bool> DisableBrowserIntegrationAsync(BrowserType browserType)
    {
        return await RemoveFromBrowserAsync(browserType);
    }

    private async Task DetectInstalledBrowsersAsync()
    {
        _installedBrowsers.Clear();

        // Detect Chrome
        await DetectChromeAsync();
        
        // Detect Edge
        await DetectEdgeAsync();
        
        // Detect Firefox
        await DetectFirefoxAsync();
        
        // Detect Opera
        await DetectOperaAsync();
    }

    private async Task DetectChromeAsync()
    {
        try
        {
            var chromePaths = new[]
            {
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "Google\\Chrome\\Application\\chrome.exe"),
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86), "Google\\Chrome\\Application\\chrome.exe"),
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Google\\Chrome\\Application\\chrome.exe")
            };

            var chromePath = chromePaths.FirstOrDefault(File.Exists);
            if (!string.IsNullOrEmpty(chromePath))
            {
                var version = FileVersionInfo.GetVersionInfo(chromePath).FileVersion ?? "Unknown";
                var profilePath = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Google\\Chrome\\User Data");
                
                var browserInfo = new BrowserInfo
                {
                    Type = BrowserType.Chrome,
                    Name = "Google Chrome",
                    Version = version,
                    ExecutablePath = chromePath,
                    ProfilePath = profilePath,
                    IsRunning = IsProcessRunning("chrome"),
                    IsIntegrated = IsChromeIntegrated(profilePath)
                };

                _installedBrowsers[BrowserType.Chrome] = browserInfo;
                _logger.LogInformation("Detected Chrome {Version} at {Path}", version, chromePath);
            }
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error detecting Chrome");
        }
    }

    private async Task DetectEdgeAsync()
    {
        try
        {
            var edgePaths = new[]
            {
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "Microsoft\\Edge\\Application\\msedge.exe"),
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86), "Microsoft\\Edge\\Application\\msedge.exe"),
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Microsoft\\Edge\\Application\\msedge.exe")
            };

            var edgePath = edgePaths.FirstOrDefault(File.Exists);
            if (!string.IsNullOrEmpty(edgePath))
            {
                var version = FileVersionInfo.GetVersionInfo(edgePath).FileVersion ?? "Unknown";
                var profilePath = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Microsoft\\Edge\\User Data");
                
                var browserInfo = new BrowserInfo
                {
                    Type = BrowserType.Edge,
                    Name = "Microsoft Edge",
                    Version = version,
                    ExecutablePath = edgePath,
                    ProfilePath = profilePath,
                    IsRunning = IsProcessRunning("msedge"),
                    IsIntegrated = IsEdgeIntegrated(profilePath)
                };

                _installedBrowsers[BrowserType.Edge] = browserInfo;
                _logger.LogInformation("Detected Edge {Version} at {Path}", version, edgePath);
            }
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error detecting Edge");
        }
    }

    private async Task DetectFirefoxAsync()
    {
        try
        {
            var firefoxPaths = new[]
            {
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "Mozilla Firefox\\firefox.exe"),
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86), "Mozilla Firefox\\firefox.exe"),
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Mozilla Firefox\\firefox.exe")
            };

            var firefoxPath = firefoxPaths.FirstOrDefault(File.Exists);
            if (!string.IsNullOrEmpty(firefoxPath))
            {
                var version = FileVersionInfo.GetVersionInfo(firefoxPath).FileVersion ?? "Unknown";
                var profilePath = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "Mozilla\\Firefox\\Profiles");
                
                var browserInfo = new BrowserInfo
                {
                    Type = BrowserType.Firefox,
                    Name = "Mozilla Firefox",
                    Version = version,
                    ExecutablePath = firefoxPath,
                    ProfilePath = profilePath,
                    IsRunning = IsProcessRunning("firefox"),
                    IsIntegrated = IsFirefoxIntegrated(profilePath)
                };

                _installedBrowsers[BrowserType.Firefox] = browserInfo;
                _logger.LogInformation("Detected Firefox {Version} at {Path}", version, firefoxPath);
            }
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error detecting Firefox");
        }
    }

    private async Task DetectOperaAsync()
    {
        try
        {
            var operaPaths = new[]
            {
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "Opera\\opera.exe"),
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86), "Opera\\opera.exe"),
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Programs\\Opera\\opera.exe")
            };

            var operaPath = operaPaths.FirstOrDefault(File.Exists);
            if (!string.IsNullOrEmpty(operaPath))
            {
                var version = FileVersionInfo.GetVersionInfo(operaPath).FileVersion ?? "Unknown";
                var profilePath = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "Opera Software\\Opera Stable");
                
                var browserInfo = new BrowserInfo
                {
                    Type = BrowserType.Opera,
                    Name = "Opera",
                    Version = version,
                    ExecutablePath = operaPath,
                    ProfilePath = profilePath,
                    IsRunning = IsProcessRunning("opera"),
                    IsIntegrated = IsOperaIntegrated(profilePath)
                };

                _installedBrowsers[BrowserType.Opera] = browserInfo;
                _logger.LogInformation("Detected Opera {Version} at {Path}", version, operaPath);
            }
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error detecting Opera");
        }
    }

    private async Task<bool> InjectIntoChromeAsync(BrowserInfo browserInfo)
    {
        try
        {
            var extensionsPath = Path.Combine(browserInfo.ProfilePath, "Extensions");
            var adblockerExtensionPath = Path.Combine(extensionsPath, "windowsadblocker");
            
            // Create extension directory
            Directory.CreateDirectory(adblockerExtensionPath);
            
            // Create manifest.json
            var manifest = CreateChromeManifest();
            var manifestPath = Path.Combine(adblockerExtensionPath, "manifest.json");
            await File.WriteAllTextAsync(manifestPath, JsonSerializer.Serialize(manifest, new JsonSerializerOptions { WriteIndented = true }));
            
            // Create content script
            var contentScript = CreateChromeContentScript();
            var contentScriptPath = Path.Combine(adblockerExtensionPath, "content.js");
            await File.WriteAllTextAsync(contentScriptPath, contentScript);
            
            // Create CSS file
            var cssContent = CreateChromeCSS();
            var cssPath = Path.Combine(adblockerExtensionPath, "styles.css");
            await File.WriteAllTextAsync(cssPath, cssContent);
            
            // Update browser info
            browserInfo.IsIntegrated = true;
            
            IntegrationStatusChanged?.Invoke(this, new BrowserIntegrationEventArgs
            {
                BrowserType = BrowserType.Chrome,
                IsIntegrated = true,
                Message = "Chrome integration completed successfully"
            });
            
            _logger.LogInformation("Successfully injected into Chrome");
            return true;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to inject into Chrome");
            return false;
        }
    }

    private async Task<bool> InjectIntoEdgeAsync(BrowserInfo browserInfo)
    {
        try
        {
            // Edge uses the same extension format as Chrome
            return await InjectIntoChromeAsync(browserInfo);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to inject into Edge");
            return false;
        }
    }

    private async Task<bool> InjectIntoFirefoxAsync(BrowserInfo browserInfo)
    {
        try
        {
            // Firefox uses a different extension format
            var extensionsPath = Path.Combine(browserInfo.ProfilePath, "extensions");
            Directory.CreateDirectory(extensionsPath);
            
            // Create extension directory
            var adblockerExtensionPath = Path.Combine(extensionsPath, "windowsadblocker@windowsadblocker.com");
            Directory.CreateDirectory(adblockerExtensionPath);
            
            // Create manifest.json
            var manifest = CreateFirefoxManifest();
            var manifestPath = Path.Combine(adblockerExtensionPath, "manifest.json");
            await File.WriteAllTextAsync(manifestPath, JsonSerializer.Serialize(manifest, new JsonSerializerOptions { WriteIndented = true }));
            
            // Create content script
            var contentScript = CreateFirefoxContentScript();
            var contentScriptPath = Path.Combine(adblockerExtensionPath, "content.js");
            await File.WriteAllTextAsync(contentScriptPath, contentScript);
            
            // Create CSS file
            var cssContent = CreateFirefoxCSS();
            var cssPath = Path.Combine(adblockerExtensionPath, "styles.css");
            await File.WriteAllTextAsync(cssPath, cssContent);
            
            // Update browser info
            browserInfo.IsIntegrated = true;
            
            IntegrationStatusChanged?.Invoke(this, new BrowserIntegrationEventArgs
            {
                BrowserType = BrowserType.Firefox,
                IsIntegrated = true,
                Message = "Firefox integration completed successfully"
            });
            
            _logger.LogInformation("Successfully injected into Firefox");
            return true;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to inject into Firefox");
            return false;
        }
    }

    private async Task<bool> RemoveFromChromeAsync(BrowserInfo browserInfo)
    {
        try
        {
            var extensionsPath = Path.Combine(browserInfo.ProfilePath, "Extensions");
            var adblockerExtensionPath = Path.Combine(extensionsPath, "windowsadblocker");
            
            if (Directory.Exists(adblockerExtensionPath))
            {
                Directory.Delete(adblockerExtensionPath, true);
            }
            
            browserInfo.IsIntegrated = false;
            
            IntegrationStatusChanged?.Invoke(this, new BrowserIntegrationEventArgs
            {
                BrowserType = BrowserType.Chrome,
                IsIntegrated = false,
                Message = "Chrome integration removed successfully"
            });
            
            return true;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to remove from Chrome");
            return false;
        }
    }

    private async Task<bool> RemoveFromEdgeAsync(BrowserInfo browserInfo)
    {
        return await RemoveFromChromeAsync(browserInfo);
    }

    private async Task<bool> RemoveFromFirefoxAsync(BrowserInfo browserInfo)
    {
        try
        {
            var extensionsPath = Path.Combine(browserInfo.ProfilePath, "extensions");
            var adblockerExtensionPath = Path.Combine(extensionsPath, "windowsadblocker@windowsadblocker.com");
            
            if (Directory.Exists(adblockerExtensionPath))
            {
                Directory.Delete(adblockerExtensionPath, true);
            }
            
            browserInfo.IsIntegrated = false;
            
            IntegrationStatusChanged?.Invoke(this, new BrowserIntegrationEventArgs
            {
                BrowserType = BrowserType.Firefox,
                IsIntegrated = false,
                Message = "Firefox integration removed successfully"
            });
            
            return true;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to remove from Firefox");
            return false;
        }
    }

    private async Task<bool> UpdateChromeFiltersAsync(BrowserInfo browserInfo, IEnumerable<BrowserFilter> filters)
    {
        try
        {
            var extensionsPath = Path.Combine(browserInfo.ProfilePath, "Extensions", "windowsadblocker");
            
            if (!Directory.Exists(extensionsPath))
            {
                return false;
            }
            
            // Update content script with new filters
            var contentScript = GenerateChromeContentScript(filters);
            var contentScriptPath = Path.Combine(extensionsPath, "content.js");
            await File.WriteAllTextAsync(contentScriptPath, contentScript);
            
            // Update CSS with new filters
            var cssContent = GenerateChromeCSS(filters);
            var cssPath = Path.Combine(extensionsPath, "styles.css");
            await File.WriteAllTextAsync(cssPath, cssContent);
            
            FilterUpdated?.Invoke(this, new BrowserFilterEventArgs
            {
                BrowserType = BrowserType.Chrome,
                FiltersUpdated = filters.Count(),
                Message = $"Updated {filters.Count()} filters for Chrome"
            });
            
            return true;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to update Chrome filters");
            return false;
        }
    }

    private async Task<bool> UpdateEdgeFiltersAsync(BrowserInfo browserInfo, IEnumerable<BrowserFilter> filters)
    {
        return await UpdateChromeFiltersAsync(browserInfo, filters);
    }

    private async Task<bool> UpdateFirefoxFiltersAsync(BrowserInfo browserInfo, IEnumerable<BrowserFilter> filters)
    {
        try
        {
            var extensionsPath = Path.Combine(browserInfo.ProfilePath, "extensions", "windowsadblocker@windowsadblocker.com");
            
            if (!Directory.Exists(extensionsPath))
            {
                return false;
            }
            
            // Update content script with new filters
            var contentScript = GenerateFirefoxContentScript(filters);
            var contentScriptPath = Path.Combine(extensionsPath, "content.js");
            await File.WriteAllTextAsync(contentScriptPath, contentScript);
            
            // Update CSS with new filters
            var cssContent = GenerateFirefoxCSS(filters);
            var cssPath = Path.Combine(extensionsPath, "styles.css");
            await File.WriteAllTextAsync(cssPath, cssContent);
            
            FilterUpdated?.Invoke(this, new BrowserFilterEventArgs
            {
                BrowserType = BrowserType.Firefox,
                FiltersUpdated = filters.Count(),
                Message = $"Updated {filters.Count()} filters for Firefox"
            });
            
            return true;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to update Firefox filters");
            return false;
        }
    }

    private async Task RefreshBrowserStatusAsync()
    {
        foreach (var browserInfo in _installedBrowsers.Values)
        {
            browserInfo.IsRunning = IsProcessRunning(Path.GetFileNameWithoutExtension(browserInfo.ExecutablePath));
        }
    }

    private bool IsProcessRunning(string processName)
    {
        try
        {
            var processes = Process.GetProcessesByName(processName);
            return processes.Length > 0;
        }
        catch
        {
            return false;
        }
    }

    private bool IsChromeIntegrated(string profilePath)
    {
        var extensionsPath = Path.Combine(profilePath, "Extensions", "windowsadblocker");
        return Directory.Exists(extensionsPath);
    }

    private bool IsEdgeIntegrated(string profilePath)
    {
        return IsChromeIntegrated(profilePath);
    }

    private bool IsFirefoxIntegrated(string profilePath)
    {
        var extensionsPath = Path.Combine(profilePath, "extensions", "windowsadblocker@windowsadblocker.com");
        return Directory.Exists(extensionsPath);
    }

    private bool IsOperaIntegrated(string profilePath)
    {
        var extensionsPath = Path.Combine(profilePath, "extensions", "windowsadblocker");
        return Directory.Exists(extensionsPath);
    }

    private object CreateChromeManifest()
    {
        return new
        {
            manifest_version = 3,
            name = "Windows AdBlocker",
            version = "1.0.0",
            description = "System-wide ad blocking for Chrome",
            permissions = new[] { "webRequest", "webRequestBlocking", "storage" },
            host_permissions = new[] { "<all_urls>" },
            content_scripts = new[]
            {
                new
                {
                    matches = new[] { "<all_urls>" },
                    js = new[] { "content.js" },
                    css = new[] { "styles.css" },
                    run_at = "document_start"
                }
            },
            background = new
            {
                service_worker = "background.js"
            }
        };
    }

    private object CreateFirefoxManifest()
    {
        return new
        {
            manifest_version = 2,
            name = "Windows AdBlocker",
            version = "1.0.0",
            description = "System-wide ad blocking for Firefox",
            permissions = new[] { "webRequest", "webRequestBlocking", "storage", "<all_urls>" },
            content_scripts = new[]
            {
                new
                {
                    matches = new[] { "<all_urls>" },
                    js = new[] { "content.js" },
                    css = new[] { "styles.css" },
                    run_at = "document_start"
                }
            },
            background = new
            {
                scripts = new[] { "background.js" }
            }
        };
    }

    private string CreateChromeContentScript()
    {
        return @"
// Windows AdBlocker Chrome Content Script
(function() {
    'use strict';
    
    // Block common ad elements
    const adSelectors = [
        '.ad', '.ads', '.advertisement', '.ad-container', '.ad-wrapper',
        '[data-ad]', '[data-adunit]', '[data-advertising]',
        'iframe[src*=\"doubleclick\"]', 'iframe[src*=\"googlesyndication\"]',
        'div[id*=\"ad\"]', 'div[class*=\"ad\"]', 'div[class*=\"ads\"]'
    ];
    
    // Remove ads
    function removeAds() {
        adSelectors.forEach(selector => {
            const elements = document.querySelectorAll(selector);
            elements.forEach(element => element.remove());
        });
    }
    
    // Run immediately and on DOM changes
    removeAds();
    
    const observer = new MutationObserver(removeAds);
    observer.observe(document.body, { childList: true, subtree: true });
    
    console.log('Windows AdBlocker Chrome extension loaded');
})();
";
    }

    private string CreateFirefoxContentScript()
    {
        return CreateChromeContentScript(); // Same implementation for Firefox
    }

    private string CreateChromeCSS()
    {
        return @"
/* Windows AdBlocker Chrome CSS */
.ad, .ads, .advertisement, .ad-container, .ad-wrapper {
    display: none !important;
    visibility: hidden !important;
}

[data-ad], [data-adunit], [data-advertising] {
    display: none !important;
    visibility: hidden !important;
}

iframe[src*=\"doubleclick\"], iframe[src*=\"googlesyndication\"] {
    display: none !important;
    visibility: hidden !important;
}

div[id*=\"ad\"]:not([id*=\"admin\"]):not([id*=\"dad\"]):not([id*=\"read\"]):not([id*=\"load\"]):not([id*=\"ready\"]),
div[class*=\"ad\"]:not([class*=\"admin\"]):not([class*=\"dad\"]):not([class*=\"read\"]):not([class*=\"load\"]):not([class*=\"ready\"]) {
    display: none !important;
    visibility: hidden !important;
}
";
    }

    private string CreateFirefoxCSS()
    {
        return CreateChromeCSS(); // Same implementation for Firefox
    }

    private string GenerateChromeContentScript(IEnumerable<BrowserFilter> filters)
    {
        var cssFilters = filters.Where(f => f.Type == FilterType.CSS).Select(f => f.Content);
        var jsFilters = filters.Where(f => f.Type == FilterType.JavaScript).Select(f => f.Content);
        
        var script = CreateChromeContentScript();
        
        // Add custom CSS filters
        if (cssFilters.Any())
        {
            script += $"\n// Custom CSS filters\nconst customCSS = `{string.Join("\n", cssFilters)}`;\nconst style = document.createElement('style');\nstyle.textContent = customCSS;\ndocument.head.appendChild(style);\n";
        }
        
        // Add custom JavaScript filters
        if (jsFilters.Any())
        {
            script += $"\n// Custom JavaScript filters\n{string.Join("\n", jsFilters)}\n";
        }
        
        return script;
    }

    private string GenerateFirefoxContentScript(IEnumerable<BrowserFilter> filters)
    {
        return GenerateChromeContentScript(filters);
    }

    private string GenerateChromeCSS(IEnumerable<BrowserFilter> filters)
    {
        var baseCSS = CreateChromeCSS();
        var customCSS = filters.Where(f => f.Type == FilterType.CSS).Select(f => f.Content);
        
        return baseCSS + "\n" + string.Join("\n", customCSS);
    }

    private string GenerateFirefoxCSS(IEnumerable<BrowserFilter> filters)
    {
        return GenerateChromeCSS(filters);
    }
}
