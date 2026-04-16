namespace WindowsAdBlocker.Models;

public class BlockedDomain
{
    public string Domain { get; set; } = string.Empty;
    public string Source { get; set; } = string.Empty;
    public bool IsEnabled { get; set; } = true;
    public DateTime AddedDate { get; set; } = DateTime.UtcNow;
    public DateTime LastUpdated { get; set; } = DateTime.UtcNow;
    public string Category { get; set; } = "General";
    public long RequestsBlocked { get; set; } = 0;
    public string? Description { get; set; }

    public override string ToString()
    {
        return $"{Domain} ({Source})";
    }

    public override bool Equals(object? obj)
    {
        return obj is BlockedDomain domain && Domain.Equals(domain.Domain, StringComparison.OrdinalIgnoreCase);
    }

    public override int GetHashCode()
    {
        return Domain.GetHashCode(StringComparison.OrdinalIgnoreCase);
    }
}

public class BlocklistSource
{
    public string Name { get; set; } = string.Empty;
    public string Url { get; set; } = string.Empty;
    public bool IsEnabled { get; set; } = true;
    public string Type { get; set; } = "Domains"; // Domains, Hosts, Adblock
    public DateTime LastUpdated { get; set; } = DateTime.MinValue;
    public int EntriesCount { get; set; } = 0;
    public long FileSize { get; set; } = 0;
    public string? Checksum { get; set; }
    public string? Description { get; set; }
    public int UpdateIntervalHours { get; set; } = 24;
}

public enum BlocklistType
{
    Domains,
    Hosts,
    Adblock
}
