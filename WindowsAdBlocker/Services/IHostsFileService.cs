using WindowsAdBlocker.Models;

namespace WindowsAdBlocker.Services;

public interface IHostsFileService
{
    Task<bool> IsProtectedAsync();
    Task<bool> BackupHostsFileAsync();
    Task<bool> RestoreHostsFileAsync();
    Task<bool> UpdateHostsFileAsync(IEnumerable<BlockedDomain> domains);
    Task<bool> ClearHostsFileAsync();
    Task<HostsFileStatus> GetStatusAsync();
    Task<IEnumerable<string>> GetBlockedDomainsAsync();
    event EventHandler<HostsFileUpdatedEventArgs>? HostsFileUpdated;
}

public class HostsFileUpdatedEventArgs : EventArgs
{
    public int DomainsAdded { get; set; }
    public int DomainsRemoved { get; set; }
    public bool Success { get; set; }
    public string Message { get; set; } = string.Empty;
}

public enum HostsFileStatus
{
    Unknown,
    Protected,
    Modified,
    Original,
    Error
}
