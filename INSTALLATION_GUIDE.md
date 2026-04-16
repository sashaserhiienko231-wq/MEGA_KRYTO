# System AdBlocker Installation Guide

This guide provides detailed instructions for installing System AdBlocker on your rooted Android device.

## Prerequisites

### System Requirements
- **Android Version**: 8.0+ (API level 26+)
- **Root Access**: Device must be rooted with Magisk, SuperSU, or equivalent
- **Storage**: Minimum 50MB free space
- **Network**: Internet connection for initial setup and updates

### Root Methods Supported
- **Magisk**: Recommended for best compatibility
- **SuperSU**: Supported but may require additional configuration
- **KingRoot**: Supported with limitations
- **Other root methods**: May work but not officially tested

## Installation Methods

### Method 1: APK Installation (Recommended)

#### Step 1: Download the APK
1. Download the latest APK from the [GitHub Releases](https://github.com/systemadblocker/systemadblocker/releases)
2. Save the APK to your device's Downloads folder

#### Step 2: Enable Unknown Sources
1. Go to Settings > Security & privacy
2. Enable "Install unknown apps" or "Unknown sources"
3. Grant permission to your file manager or browser

#### Step 3: Install the APK
1. Open the downloaded APK file
2. Tap "Install"
3. Wait for installation to complete

#### Step 4: Grant Root Permissions
1. Open System AdBlocker app
2. Grant root permissions when prompted by your root manager
3. Ensure all permissions are granted

#### Step 5: Initial Setup
1. The app will automatically check root access
2. Follow the on-screen instructions
3. Enable ad blocking using the main toggle

### Method 2: Magisk Module Installation

#### Step 1: Download Module
1. Download the latest Magisk module ZIP from releases
2. Save to your device's Downloads folder

#### Step 2: Flash Module
1. Open Magisk Manager
2. Tap "Modules" tab
3. Tap "Install from storage"
4. Select the downloaded ZIP file
5. Wait for installation to complete
6. Reboot your device when prompted

#### Step 3: Install Companion App
1. Install the System AdBlocker APK (Method 1, steps 1-3)
2. Open the app to control the module

### Method 3: Manual Installation (Advanced)

#### Step 1: Extract Files
1. Download the source code ZIP
2. Extract to a folder on your device
3. Copy scripts to `/data/local/tmp/adblocker/`

#### Step 2: Set Permissions
```bash
# Using ADB shell
adb shell
su
chmod +x /data/local/tmp/adblocker/*.sh
```

#### Step 3: Run Installation
```bash
# Enable ad blocking
/data/local/tmp/adblocker/enable_adblocking.sh
```

## Post-Installation Setup

### Initial Configuration
1. **Check Root Access**: Verify root permissions are granted
2. **Update Blocklists**: Download the latest ad blocklists
3. **Configure Settings**: Adjust preferences as needed
4. **Test Blocking**: Verify ads are being blocked

### Recommended Settings

#### Blocklist Configuration
- Enable OISD Full Blocklist
- Enable StevenBlack Hosts
- Enable AdAway Community
- Set update frequency to "Weekly"

#### Network Settings
- Enable DNS Override (optional)
- Set DNS to AdGuard (94.140.14.14)
- Enable app firewall if needed

#### YouTube Settings
- Enable YouTube ad blocking
- Disable suggestions (optional)
- Disable comments (optional)

## Troubleshooting

### Common Issues

#### Root Access Denied
**Problem**: App shows "Root access denied"
**Solution**:
1. Open your root manager (Magisk, SuperSU)
2. Find System AdBlocker in app list
3. Grant root permissions
4. Restart the app

#### Mount System Failed
**Problem**: "Failed to mount /system as read-write"
**Solution**:
1. Ensure device is properly rooted
2. Try rebooting device
3. Check if system partition is mountable
4. Use Magisk module method instead

#### Blocklist Update Failed
**Problem**: Blocklist updates fail
**Solution**:
1. Check internet connection
2. Verify DNS settings
3. Try manual update
4. Clear app cache and retry

#### Ads Not Blocked
**Problem**: Ads still appear after enabling
**Solution**:
1. Reboot device
2. Verify hosts file is modified
3. Check iptables rules
4. Update blocklists
5. Try DNS override

### Advanced Troubleshooting

#### Check Hosts File
```bash
# Using ADB
adb shell
su
cat /system/etc/hosts
```

#### Check iptables Rules
```bash
# Using ADB
adb shell
su
iptables -L OUTPUT -v -n
```

#### Check Logs
```bash
# Using ADB
adb shell
su
cat /data/local/tmp/adblocker/enable.log
```

## Uninstallation

### Method 1: Through App
1. Open System AdBlocker
2. Disable ad blocking
3. Uninstall app normally

### Method 2: Manual Cleanup
```bash
# Using ADB
adb shell
su
/data/local/tmp/adblocker/disable_adblocking.sh
rm -rf /data/local/tmp/adblocker
```

### Method 3: Magisk Module
1. Open Magisk Manager
2. Go to Modules tab
3. Find System AdBlocker
4. Tap "Remove"
5. Reboot device

## Verification

### Test Ad Blocking
1. Open a web browser
2. Visit a site known for ads
3. Check if ads are blocked
4. Verify in app statistics

### Check System Files
```bash
# Verify hosts file
adb shell "cat /system/etc/hosts | grep 0.0.0.0"

# Check iptables rules
adb shell "iptables -L | grep ADBLOCK"
```

### Monitor Statistics
1. Open System AdBlocker app
2. Check statistics section
3. Verify ads blocked count increases
4. Monitor domains blocked

## Performance Impact

### Expected Impact
- **Battery**: <2% additional drain
- **Memory**: <50MB background usage
- **Boot Time**: <3 seconds additional delay
- **Network**: No impact on connection speed

### Optimization Tips
- Update blocklists during off-peak hours
- Use Wi-Fi for large downloads
- Enable auto-update for convenience
- Monitor statistics regularly

## Security Considerations

### Root Safety
- Always verify app permissions
- Use official sources only
- Check file hashes before installation
- Backup device before installation

### Privacy Protection
- App works completely offline
- No data transmitted to servers
- All blocking performed locally
- No telemetry or analytics

## Support Resources

### Documentation
- [Main README](README.md)
- [GitHub Wiki](https://github.com/systemadblocker/systemadblocker/wiki)
- [API Documentation](docs/API.md)

### Community
- [GitHub Issues](https://github.com/systemadblocker/systemadblocker/issues)
- [Discord Server](https://discord.gg/systemadblocker)
- [XDA Forum Thread](https://forum.xda-developers.com/systemadblocker)

### Contact
- Email: support@systemadblocker.com
- Twitter: @SystemAdBlocker
- Website: systemadblocker.com

## Frequently Asked Questions

### Q: Does this work without root?
A: No, root access is required for system-level modifications.

### Q: Will this affect my device performance?
A: Minimal impact (<2% battery, <50MB memory).

### Q: Can I use this alongside other ad blockers?
A: Not recommended - may cause conflicts.

### Q: How do I whitelist a domain?
A: Use the whitelist feature in the app settings.

### Q: What happens if I uninstall the app?
A: Ad blocking is disabled and system files restored.

### Q: Is this safe for banking apps?
A: Yes, but whitelist banking domains if issues occur.

### Q: Can I use this on custom ROMs?
A: Yes, works on most custom ROMs with proper root.

### Q: How often are blocklists updated?
A: Configurable - daily, weekly, monthly, or manual.

## Legal Notice

This software is provided "as-is" without warranty. Use at your own risk. The developers are not responsible for any damage to your device or data loss. Always create backups before using system modification tools.

---

**Version**: 1.0.0  
**Last Updated**: 2024-04-16  
**Compatibility**: Android 8.0+ with root access
