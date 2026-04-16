using Microsoft.Extensions.Configuration;
using Microsoft.Extensions.Logging;
using System.Security;
using System.Security.Principal;
using WindowsAdBlocker.Models;

namespace WindowsAdBlocker.Services;

public class HostsFileService : IHostsFileService
{
    private readonly ILogger<HostsFileService> _logger;
    private readonly IConfiguration _configuration;
    private readonly string _hostsPath;
    private readonly string _backupPath;
    private readonly object _lockObject = new();

    public event EventHandler<HostsFileUpdatedEventArgs>? HostsFileUpdated;

    public HostsFileService(ILogger<HostsFileService> logger, IConfiguration configuration)
    {
        _logger = logger;
        _configuration = configuration;
        _hostsPath = _configuration["AdBlocker:HostsFilePath"] ?? @"C:\Windows\System32\drivers\etc\hosts";
        _backupPath = _configuration["AdBlocker:HostsBackupPath"] ?? @"C:\Windows\System32\drivers\etc\hosts.backup";
    }

    public async Task<bool> IsProtectedAsync()
    {
        try
        {
            if (!IsRunningAsAdministrator())
            {
                _logger.LogWarning("Not running as administrator");
                return false;
            }

            var fileInfo = new FileInfo(_hostsPath);
            if (!fileInfo.Exists)
            {
                _logger.LogError("Hosts file not found at {Path}", _hostsPath);
                return false;
            }

            var attributes = fileInfo.GetAttributes();
            return (attributes & FileAttributes.ReadOnly) != 0;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error checking hosts file protection status");
            return false;
        }
    }

    public async Task<bool> BackupHostsFileAsync()
    {
        try
        {
            if (!IsRunningAsAdministrator())
            {
                _logger.LogError("Administrator privileges required to backup hosts file");
                return false;
            }

            lock (_lockObject)
            {
                if (!File.Exists(_hostsPath))
                {
                    _logger.LogError("Hosts file not found at {Path}", _hostsPath);
                    return false;
                }

                // Create backup directory if it doesn't exist
                var backupDir = Path.GetDirectoryName(_backupPath);
                if (!string.IsNullOrEmpty(backupDir) && !Directory.Exists(backupDir))
                {
                    Directory.CreateDirectory(backupDir);
                }

                // Copy original hosts file to backup
                File.Copy(_hostsPath, _backupPath, true);
                _logger.LogInformation("Hosts file backed up to {Path}", _backupPath);
                return true;
            }
        }
        catch (UnauthorizedAccessException ex)
        {
            _logger.LogError(ex, "Access denied when backing up hosts file");
            return false;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error backing up hosts file");
            return false;
        }
    }

    public async Task<bool> RestoreHostsFileAsync()
    {
        try
        {
            if (!IsRunningAsAdministrator())
            {
                _logger.LogError("Administrator privileges required to restore hosts file");
                return false;
            }

            lock (_lockObject)
            {
                if (!File.Exists(_backupPath))
                {
                    _logger.LogError("Backup hosts file not found at {Path}", _backupPath);
                    return false;
                }

                // Remove read-only attribute if present
                var attributes = File.GetAttributes(_hostsPath);
                if ((attributes & FileAttributes.ReadOnly) != 0)
                {
                    File.SetAttributes(_hostsPath, attributes & ~FileAttributes.ReadOnly);
                }

                // Restore from backup
                File.Copy(_backupPath, _hostsPath, true);
                _logger.LogInformation("Hosts file restored from backup");
                return true;
            }
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error restoring hosts file");
            return false;
        }
    }

    public async Task<bool> UpdateHostsFileAsync(IEnumerable<BlockedDomain> domains)
    {
        try
        {
            if (!IsRunningAsAdministrator())
            {
                _logger.LogError("Administrator privileges required to update hosts file");
                HostsFileUpdated?.Invoke(this, new HostsFileUpdatedEventArgs
                {
                    Success = false,
                    Message = "Administrator privileges required"
                });
                return false;
            }

            lock (_lockObject)
            {
                // Create backup if it doesn't exist
                if (!File.Exists(_backupPath))
                {
                    if (!BackupHostsFileAsync().Result)
                    {
                        _logger.LogError("Failed to create backup of hosts file");
                        return false;
                    }
                }

                // Read original hosts file content
                var originalLines = new List<string>();
                if (File.Exists(_hostsPath))
                {
                    originalLines.AddRange(File.ReadAllLines(_hostsPath));
                }
                else
                {
                    // Create default hosts file content
                    originalLines.Add("# Copyright (c) 1993-2009 Microsoft Corp.");
                    originalLines.Add("#");
                    originalLines.Add("# This is a sample HOSTS file used by Microsoft TCP/IP for Windows.");
                    originalLines.Add("#");
                    originalLines.Add("# This file contains the mappings of IP addresses to host names. Each");
                    originalLines.Add("# entry should be kept on an individual line. The IP address should");
                    originalLines.Add("# be placed in the first column followed by the corresponding host name.");
                    originalLines.Add("# The IP address and the host name should be separated by at least one");
                    originalLines.Add("# space.");
                    originalLines.Add("#");
                    originalLines.Add("# Additionally, comments (such as these) may be inserted on individual");
                    originalLines.Add("# lines or following the machine name denoted by a '#' symbol.");
                    originalLines.Add("#");
                    originalLines.Add("# For example:");
                    originalLines.Add("#");
                    originalLines.Add("#      102.54.94.97     rhino.acme.com          # source server");
                    originalLines.Add("#       38.25.63.10     x.acme.com              # x client host");
                    originalLines.Add("#");
                    originalLines.Add("127.0.0.1       localhost");
                    originalLines.Add("::1             localhost");
                }

                // Remove existing ad blocking entries
                var filteredLines = originalLines.Where(line => 
                    !line.StartsWith("0.0.0.0") || 
                    !line.Contains("# WindowsAdBlocker")).ToList();

                // Add ad blocking entries
                var newLines = new List<string>(filteredLines);
                newLines.Add("");
                newLines.Add("# WindowsAdBlocker Generated Entries");
                newLines.Add($"# Generated on: {DateTime.Now:yyyy-MM-dd HH:mm:ss}");
                newLines.Add($"# Total domains blocked: {domains.Count()}");
                newLines.Add("");

                foreach (var domain in domains.Where(d => d.IsEnabled))
                {
                    newLines.Add($"0.0.0.0 {domain.Domain} # WindowsAdBlocker - {domain.Source}");
                }

                // Remove read-only attribute if present
                var attributes = File.GetAttributes(_hostsPath);
                if ((attributes & FileAttributes.ReadOnly) != 0)
                {
                    File.SetAttributes(_hostsPath, attributes & ~FileAttributes.ReadOnly);
                }

                // Write updated hosts file
                File.WriteAllLines(_hostsPath, newLines);
                
                // Restore read-only attribute
                File.SetAttributes(_hostsPath, attributes | FileAttributes.ReadOnly);

                _logger.LogInformation("Hosts file updated with {Count} domains", domains.Count(d => d.IsEnabled));

                HostsFileUpdated?.Invoke(this, new HostsFileUpdatedEventArgs
                {
                    Success = true,
                    DomainsAdded = domains.Count(d => d.IsEnabled),
                    Message = $"Successfully added {domains.Count(d => d.IsEnabled)} domains to hosts file"
                });

                return true;
            }
        }
        catch (UnauthorizedAccessException ex)
        {
            _logger.LogError(ex, "Access denied when updating hosts file");
            HostsFileUpdated?.Invoke(this, new HostsFileUpdatedEventArgs
            {
                Success = false,
                Message = "Access denied. Please run as administrator."
            });
            return false;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error updating hosts file");
            HostsFileUpdated?.Invoke(this, new HostsFileUpdatedEventArgs
            {
                Success = false,
                Message = $"Error updating hosts file: {ex.Message}"
            });
            return false;
        }
    }

    public async Task<bool> ClearHostsFileAsync()
    {
        try
        {
            if (!IsRunningAsAdministrator())
            {
                _logger.LogError("Administrator privileges required to clear hosts file");
                return false;
            }

            lock (_lockObject)
            {
                if (!File.Exists(_backupPath))
                {
                    _logger.LogError("Backup hosts file not found. Cannot restore original.");
                    return false;
                }

                // Remove read-only attribute if present
                var attributes = File.GetAttributes(_hostsPath);
                if ((attributes & FileAttributes.ReadOnly) != 0)
                {
                    File.SetAttributes(_hostsPath, attributes & ~FileAttributes.ReadOnly);
                }

                // Restore original hosts file
                File.Copy(_backupPath, _hostsPath, true);
                
                // Restore read-only attribute
                File.SetAttributes(_hostsPath, attributes | FileAttributes.ReadOnly);

                _logger.LogInformation("Hosts file cleared and restored to original state");
                return true;
            }
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error clearing hosts file");
            return false;
        }
    }

    public async Task<HostsFileStatus> GetStatusAsync()
    {
        try
        {
            if (!File.Exists(_hostsPath))
            {
                return HostsFileStatus.Error;
            }

            var content = await File.ReadAllTextAsync(_hostsPath);
            
            if (content.Contains("# WindowsAdBlocker Generated Entries"))
            {
                return HostsFileStatus.Modified;
            }

            if (await IsProtectedAsync())
            {
                return HostsFileStatus.Protected;
            }

            return HostsFileStatus.Original;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error getting hosts file status");
            return HostsFileStatus.Error;
        }
    }

    public async Task<IEnumerable<string>> GetBlockedDomainsAsync()
    {
        try
        {
            if (!File.Exists(_hostsPath))
            {
                return Enumerable.Empty<string>();
            }

            var lines = await File.ReadAllLinesAsync(_hostsPath);
            var domains = lines
                .Where(line => line.StartsWith("0.0.0.0") && line.Contains("# WindowsAdBlocker"))
                .Select(line => 
                {
                    var parts = line.Split(new[] { ' ', '\t' }, StringSplitOptions.RemoveEmptyEntries);
                    return parts.Length > 1 ? parts[1] : string.Empty;
                })
                .Where(domain => !string.IsNullOrEmpty(domain))
                .ToList();

            return domains;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error getting blocked domains from hosts file");
            return Enumerable.Empty<string>();
        }
    }

    private bool IsRunningAsAdministrator()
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
}
