# Windows AdBlocker Installation Guide

This comprehensive guide covers all installation methods for Windows AdBlocker, including system requirements, troubleshooting, and advanced configuration options..

## System Requirements

### Minimum Requirements
- **Operating System**: Windows 10 (version 1903) or later
- **Architecture**: x64 or ARM64
- **Memory**: 4GB RAM
- **Storage**: 100MB free space
- **Privileges**: Administrator access required

### Recommended Requirements
- **Operating System**: Windows 11 (latest version)
- **Memory**: 8GB RAM or more
- **Storage**: 500MB free space
- **Network**: Internet connection for blocklist updates

### Supported Windows Versions
- Windows 10 (1903 and later)
- Windows 11 (all versions)
- Windows Server 2019 and later
- Windows 10/11 IoT editions

### Compatibility Notes
- **Windows 7/8**: Not supported (missing required APIs)
- **Windows 10 S**: Not supported (cannot run unsigned applications)
- **ARM32**: Not supported (requires ARM64 or x64)

## Installation Methods

### Method 1: Standard Installer (Recommended)

#### Step 1: Download the Installer
1. Visit the official GitHub releases page
2. Download `WindowsAdBlocker-Setup.exe`
3. Verify the digital signature:
   - Right-click the file
   - Select "Properties"
   - Click "Digital Signatures" tab
   - Verify "WindowsAdBlocker Team" signature

#### Step 2: Run the Installer
1. Right-click `WindowsAdBlocker-Setup.exe`
2. Select "Run as administrator"
3. If User Account Control (UAC) appears, click "Yes"

#### Step 3: Follow the Installation Wizard
1. **Welcome Screen**: Click "Next"
2. **License Agreement**: Read and accept the MIT license
3. **Installation Path**: Choose installation directory (default: `C:\Program Files\Windows AdBlocker`)
4. **Components**: Select components to install:
   - Main Application (required)
   - Windows Service (recommended)
   - Command-line Interface (optional)
5. **Start Menu**: Create start menu shortcuts
6. **Desktop Shortcut**: Create desktop shortcut (optional)
7. **Install**: Click "Install" to begin installation

#### Step 4: Complete Installation
1. Wait for installation to complete
2. Click "Finish" when prompted
3. Reboot your computer when requested

#### Step 5: Initial Setup
1. Launch Windows AdBlocker from Start Menu
2. Grant administrator privileges when prompted
3. Follow the initial setup wizard
4. Enable ad blocking protection

### Method 2: Portable Version

#### Step 1: Download Portable Package
1. Download `WindowsAdBlocker-Portable.zip`
2. Extract to a folder of your choice
3. Ensure the folder has write permissions

#### Step 2: Run the Application
1. Navigate to the extracted folder
2. Right-click `WindowsAdBlocker.exe`
3. Select "Run as administrator"
4. Grant UAC permission if prompted

#### Step 3: Initial Configuration
1. The application will create configuration files in:
   - `%LOCALAPPDATA%\WindowsAdBlocker\`
   - `%PROGRAMDATA%\WindowsAdBlocker\`
2. Follow the initial setup wizard
3. Enable protection as needed

### Method 3: Windows Service Installation

#### Prerequisites
- Install the main application first using Method 1 or 2
- Have administrator privileges

#### Step 1: Install the Service
1. Open Command Prompt as administrator
2. Navigate to the installation directory:
   ```cmd
   cd "C:\Program Files\Windows AdBlocker"
   ```
3. Install the service:
   ```cmd
   WindowsAdBlocker.Service.exe install
   ```

#### Step 2: Configure the Service
1. Set service startup type:
   ```cmd
   sc config WindowsAdBlockerService start=auto
   ```
2. Set service description:
   ```cmd
   sc description WindowsAdBlockerService "Background service for system-wide ad blocking"
   ```

#### Step 3: Start the Service
```cmd
net start WindowsAdBlockerService
```

#### Step 4: Verify Service Status
```cmd
sc query WindowsAdBlockerService
```

### Method 4: Silent Installation (Enterprise)

#### Command Line Parameters
```cmd
WindowsAdBlocker-Setup.exe /quiet /norestart /log "install.log"
```

#### Available Parameters
- `/quiet`: Silent installation with no UI
- `/norestart`: Suppress reboot prompt
- `/log "file"`: Create installation log
- `/install DIR="path"`: Custom installation directory
- `/components "comp1,comp2"`: Select components

#### PowerShell Script
```powershell
# Download installer
Invoke-WebRequest -Uri "https://github.com/windowsadblocker/releases/latest/WindowsAdBlocker-Setup.exe" -OutFile "WindowsAdBlocker-Setup.exe"

# Silent installation
Start-Process -FilePath "WindowsAdBlocker-Setup.exe" -ArgumentList "/quiet", "/norestart" -Wait

# Verify installation
if (Test-Path "C:\Program Files\Windows AdBlocker\WindowsAdBlocker.exe") {
    Write-Host "Installation successful"
} else {
    Write-Host "Installation failed"
}
```

## Post-Installation Configuration

### Initial Setup Wizard
1. **Welcome Screen**: Overview of features
2. **Protection Mode**: Choose protection level:
   - Standard: Basic ad blocking
   - Enhanced: Includes tracker blocking
   - Maximum: All blocking features
3. **Blocklist Selection**: Choose blocklist sources
4. **Browser Integration**: Select browsers to protect
5. **Network Settings**: Configure DNS and firewall
6. **Complete Setup**: Enable protection

### Manual Configuration

#### Enable/Disable Protection
```cmd
# Enable protection
adblocker enable

# Disable protection
adblocker disable

# Check status
adblocker status
```

#### Configure Blocklists
```cmd
# Update all blocklists
adblocker update

# Update specific source
adblocker update --source EasyList

# List blocklist sources
adblocker config show
```

#### Browser Integration
```cmd
# List installed browsers
adblocker browsers list

# Inject into Chrome
adblocker browsers inject chrome

# Remove from Firefox
adblocker browsers remove firefox
```

## Troubleshooting

### Installation Issues

#### "Windows Protected Your PC"
**Problem**: Windows Defender blocks the installer
**Solution**:
1. Open Windows Security
2. Go to "Virus & threat protection"
3. Click "Protection history"
4. Find the blocked item and click "Allow on device"
5. Re-run the installer

#### "This App Can't Run"
**Problem**: Application won't start
**Solution**:
1. Check if running as administrator
2. Verify Windows version compatibility
3. Install required Windows updates
4. Check .NET 6.0 Runtime installation

#### "Service Installation Failed"
**Problem**: Windows service won't install
**Solution**:
1. Run Command Prompt as administrator
2. Check if service already exists: `sc query WindowsAdBlockerService`
3. Remove existing service: `sc delete WindowsAdBlockerService`
4. Reinstall service: `WindowsAdBlocker.Service.exe install`

### Runtime Issues

#### DNS Server Won't Start
**Problem**: Port 53 is already in use
**Solution**:
1. Check what's using port 53:
   ```cmd
   netstat -ano | findstr :53
   ```
2. Stop conflicting service or change port in configuration
3. Restart Windows AdBlocker service

#### Browser Extension Not Working
**Problem**: Ad blocking not working in browser
**Solution**:
1. Reinstall browser integration:
   ```cmd
   adblocker browsers remove chrome
   adblocker browsers inject chrome
   ```
2. Clear browser cache and cookies
3. Restart browser
4. Check browser compatibility

#### High Memory Usage
**Problem**: Application using too much memory
**Solution**:
1. Check blocklist size: `adblocker stats`
2. Reduce blocklist sources if needed
3. Clear DNS cache: Restart service
4. Check for memory leaks in logs

### Performance Issues

#### Slow System Startup
**Problem**: System takes longer to boot
**Solution**:
1. Disable auto-start of main application
2. Use Windows Service instead
3. Reduce number of blocklist sources
4. Exclude from antivirus scanning

#### Network Performance Degradation
**Problem**: Internet seems slower
**Solution**:
1. Check DNS server status: `adblocker dns status`
2. Disable gaming mode if enabled
3. Use faster upstream DNS servers
4. Check firewall rules for false positives

## Advanced Configuration

### Custom Blocklists
Add custom blocklist sources:
```json
{
  "AdBlocker": {
    "Blocklists": {
      "Sources": [
        {
          "Name": "CustomBlocklist",
          "Url": "https://example.com/blocklist.txt",
          "Enabled": true,
          "Type": "Domains"
        }
      ]
    }
  }
}
```

### DNS Configuration
Custom DNS settings:
```json
{
  "AdBlocker": {
    "DnsServer": {
      "Port": 5353,
      "UpstreamServers": ["9.9.9.9", "1.1.1.1"],
      "CacheSize": 20000,
      "CacheTtl": 600
    }
  }
}
```

### Firewall Rules
Custom firewall rules:
```cmd
# Add custom rule
adblocker firewall add --name "CustomRule" --action block --protocol tcp --port 8080

# List all rules
adblocker firewall list

# Remove rule
adblocker firewall remove CustomRule
```

### Gaming Mode
Enable gaming mode for low latency:
```cmd
# Enable gaming mode
adblocker config set Gaming:Mode true

# Check current mode
adblocker status --verbose
```

## Uninstallation

### Method 1: Standard Uninstall
1. Open "Apps & features" in Windows Settings
2. Find "Windows AdBlocker"
3. Click "Uninstall"
4. Follow the uninstall wizard
5. Reboot when prompted

### Method 2: Manual Uninstall
```cmd
# Stop service
net stop WindowsAdBlockerService

# Remove service
WindowsAdBlocker.Service.exe uninstall

# Remove application files
rmdir /s /q "C:\Program Files\Windows AdBlocker"

# Remove configuration files
rmdir /s /q "%LOCALAPPDATA%\WindowsAdBlocker"
rmdir /s /q "%PROGRAMDATA%\WindowsAdBlocker"

# Remove registry entries
reg delete "HKLM\SOFTWARE\WindowsAdBlocker" /f
```

### Method 3: Silent Uninstall
```cmd
WindowsAdBlocker-Setup.exe /quiet /uninstall /norestart
```

## Verification

### Verify Installation
```cmd
# Check application status
adblocker status

# Check service status
sc query WindowsAdBlockerService

# Check all components
adblocker status --verbose
```

### Verify Protection
1. Open a web browser
2. Visit a site known for ads
3. Check if ads are blocked
4. Monitor statistics in the application

### Verify Performance
1. Monitor CPU and memory usage
2. Check network performance
3. Test system startup time
4. Verify gaming performance

## Security Considerations

### Digital Signature Verification
Always verify the digital signature of downloaded files:
```cmd
signtool verify /v WindowsAdBlocker-Setup.exe
```

### Antivirus Exclusions
Add Windows AdBlocker to antivirus exclusions:
- Installation directory
- Executable files
- Configuration files

### Network Security
- Use HTTPS for blocklist downloads
- Verify blocklist source authenticity
- Monitor network traffic for anomalies

## Support Resources

### Documentation
- [User Manual](docs/USER_MANUAL.md)
- [Developer Guide](docs/DEVELOPER_GUIDE.md)
- [API Reference](docs/API_REFERENCE.md)
- [FAQ](docs/FAQ.md)

### Community Support
- [GitHub Issues](https://github.com/windowsadblocker/windowsadblocker/issues)
- [Discord Server](https://discord.gg/windowsadblocker)
- [Reddit](https://reddit.com/r/WindowsAdBlocker)
- [Forum](https://forum.windowsadblocker.com)

### Direct Support
- **Email**: support@windowsadblocker.com
- **Twitter**: @WindowsAdBlocker
- **Website**: windowsadblocker.com

## Enterprise Deployment

### Group Policy (GPO)
Deploy via Group Policy Software Installation:
1. Create GPO for software deployment
2. Add MSI package to GPO
3. Assign to computers or users
4. Configure deployment options

### Configuration Management
Deploy custom configuration:
```powershell
# Create configuration script
$config = @{
    "AdBlocker:DnsServer:Enabled" = $true
    "AdBlocker:Firewall:Enabled" = $true
    "AdBlocker:Gaming:Mode" = $false
}

# Apply configuration
$config | ConvertTo-Json | Out-File "C:\ProgramData\WindowsAdBlocker\appsettings.json"
```

### Monitoring and Logging
Configure centralized logging:
```json
{
  "Logging": {
    "LogLevel": {
      "Default": "Information",
      "Microsoft": "Warning"
    },
    "EventLog": {
      "LogLevel": "Information",
      "EventSourceName": "WindowsAdBlocker"
    }
  }
}
```

## Frequently Asked Questions

### Q: Do I need administrator privileges?
A: Yes, administrator privileges are required for system-level modifications.

### Q: Will this slow down my computer?
A: No, the application is optimized for minimal performance impact (<2% CPU, <50MB memory).

### Q: Can I use this alongside other ad blockers?
A: Not recommended, as it may cause conflicts and reduced performance.

### Q: Does this work on Windows 7 or 8?
A: No, Windows 10 (1903) or later is required.

### Q: How do I whitelist a domain?
A: Use the CLI command: `adblocker whitelist add domain.com`

### Q: Can I customize the blocklists?
A: Yes, you can add custom blocklist sources in the configuration.

### Q: What happens if I uninstall?
A: All system modifications are automatically reverted during uninstallation.

---

**Windows AdBlocker** - Maximum ad blocking without breaking your system.
