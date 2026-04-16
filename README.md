# System AdBlocker - Advanced Multi-Module Ad Blocking System

A comprehensive Android application that achieves maximum ad blocking through multiple advanced techniques including AI-powered visual detection, VPN-level filtering, LSPosed runtime hooking, and root-level system integration.

## Features

### Multi-Module Architecture
- **AI Detection Module**: Visual AI-powered ad detection using TensorFlow Lite
- **VPN Module**: Network-level ad filtering with custom routing
- **LSPosed Module**: Runtime hooking for app-level ad blocking
- **Root Module**: System-level modifications for maximum coverage
- **Unified Control**: Single app interface for all blocking methods

### AI-Powered Detection
- **Visual Recognition**: Real-time screen analysis for ad detection
- **Machine Learning**: TensorFlow Lite model for pattern recognition
- **Smart Overlays**: Automatic ad blocking with user controls
- **Performance Optimized**: <50ms inference time with adaptive throttling
- **Privacy-First**: All processing happens on-device

### Network-Level Blocking
- **VPN Service**: Custom VPN implementation with ad filtering
- **DNS Override**: Support for AdGuard, Cloudflare Family, custom DNS
- **iptables Rules**: Advanced network traffic filtering
- **Protocol Filtering**: HTTP, HTTPS, and custom protocol blocking
- **Zero Battery Impact**: Optimized for minimal power consumption

### Runtime Hooking
- **LSPosed Integration**: Runtime method interception for ad SDKs
- **App-Level Blocking**: Block ads within individual applications
- **SDK Hooking**: Google Ads, Facebook, Unity, AppLovin support
- **UI Manipulation**: Remove ad views dynamically
- **Fallback Systems**: Multiple detection methods ensure reliability

### System-Level Integration
- **Root Access**: System file modifications for maximum coverage
- **Hosts File**: `/system/etc/hosts` modification with persistence
- **System Properties**: DNS and network configuration changes
- **Boot Scripts**: Automatic initialization on device startup
- **Magisk Module**: Deep system integration

### Advanced Filtering
- **Multiple Blocklists**: OISD, StevenBlack, AdAway, custom sources
- **Auto-Update**: Daily, weekly, monthly automatic updates
- **YouTube Ad Blocking**: Specialized rules for all YouTube ads
- **HTTPS Blocking**: Certificate pinning and fallback mechanisms
- **Per-App Firewall**: Granular internet access control

### Performance & Security
- **Zero Battery Impact**: Optimized for minimal resource usage
- **Fast Boot**: Quick initialization on system startup
- **No Telemetry**: Fully offline capable, no data collection
- **Privacy Focused**: All operations performed locally
- **Module Isolation**: Independent operation if one module fails

### Performance & Security
- **Zero Battery Impact**: Optimized for minimal resource usage
- **Fast Boot**: Quick initialization on system startup
- **No Telemetry**: Fully offline capable, no data collection
- **Privacy Focused**: All operations performed locally

### User Interface
- **Simple Toggle**: One-click enable/disable functionality
- **Real-time Statistics**: Track ads blocked, domains blocked, requests blocked
- **Whitelist/Blacklist**: Custom domain management
- **Settings Panel**: Comprehensive configuration options

## Requirements

- **Root Access**: Android device must be rooted (Magisk, SuperSU, etc.)
- **Android Version**: 8.0+ (API level 26+)
- **Storage**: 50MB available space
- **Network**: Internet connection for blocklist updates

## Installation

### Method 1: APK Installation
1. Download the APK from releases
2. Enable "Install from unknown sources" in settings
3. Install the APK
4. Grant root permissions when prompted
5. Enable ad blocking through the app

### Method 2: Magisk Module
1. Download the Magisk module ZIP
2. Flash through Magisk Manager
3. Reboot device
4. Install companion app for control

## Usage

### Basic Operation
1. **Enable Ad Blocking**: Tap the main toggle button
2. **Update Blocklists**: Use the update button for latest lists
3. **Configure Settings**: Access settings for advanced options
4. **Monitor Statistics**: View blocking statistics on main screen

### Advanced Configuration
- **DNS Override**: Set custom DNS servers in Network settings
- **App Firewall**: Configure per-app internet access
- **YouTube Blocking**: Enable specialized YouTube ad blocking
- **Custom Blocklists**: Add your own blocklist URLs

## Technical Architecture

### Core Components
- **RootManager**: Handles root operations and system modifications
- **BlocklistManager**: Downloads and manages multiple ad blocklists
- **IptablesManager**: Manages network filtering rules
- **AppFirewall**: Per-app network access control
- **NetworkMonitor**: Monitors network state and connectivity

### System Integration
- **Hosts File**: `/system/etc/hosts` modification for DNS-level blocking
- **iptables Rules**: Custom chains for network traffic filtering
- **DNS Override**: System property modification for custom DNS
- **Boot Scripts**: Automatic initialization on device startup

### Database Schema
- **AdsEntity**: Stores blocked ads information
- **BlocklistEntity**: Manages blocklist sources and metadata
- **StatsEntity**: Tracks blocking statistics
- **WhitelistEntity**: User-defined whitelist entries

## Blocklist Sources

### Default Sources
- **OISD Full**: Comprehensive ad and tracker blocking
- **StevenBlack**: Unified hosts file with multiple sources
- **AdAway**: Community-maintained hosts file
- **YouTube**: Specialized YouTube ad blocking rules

### Custom Sources
- Add custom blocklist URLs through settings
- Support for hosts file format
- Automatic parsing and validation
- Regular update scheduling

## Security Considerations

### Root Safety
- All root commands validated before execution
- System file backups created before modification
- Proper error handling and rollback mechanisms
- Permission checks and validation

### Privacy Protection
- No telemetry or analytics collection
- All operations performed locally
- No data transmitted to external servers
- User data encryption where applicable

## Performance Optimization

### Battery Efficiency
- Minimal background processing
- Efficient blocklist updates
- Smart refresh intervals
- Resource-conscious operations

### Memory Management
- Lazy loading of blocklists
- Efficient data structures
- Memory leak prevention
- Background task optimization

## Troubleshooting

### Common Issues
- **Root Access Denied**: Ensure proper root permissions
- **Mount Failed**: Check system partition status
- **Update Failed**: Verify network connectivity
- **Blocking Ineffective**: Reboot device after changes

### Logs and Debugging
- Enable debug logging in settings
- Check logcat for error messages
- Review system logs in `/data/local/tmp/adblocker/`
- Use ADB for advanced debugging

## Development

### Building from Source
```bash
# Clone repository
git clone https://github.com/systemadblocker/systemadblocker.git

# Build APK
./gradlew assembleDebug

# Build release
./gradlew assembleRelease
```

### Dependencies
- **libsu**: Root access library
- **Room**: Database management
- **WorkManager**: Background task scheduling
- **OkHttp**: Network operations
- **Material Components**: UI framework

## Contributing

1. Fork the repository
2. Create feature branch
3. Make changes with proper testing
4. Submit pull request
5. Follow code style guidelines

## License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

## Support

- **Issues**: Report bugs through GitHub Issues
- **Discussions**: Feature requests and general discussion
- **Documentation**: Check wiki for detailed guides
- **Community**: Join our Discord server for support

## Changelog

### Version 1.0.0
- Initial release
- Core ad blocking functionality
- Root integration
- Multiple blocklist support
- Basic UI and settings
- Magisk module support

## Disclaimer

This application requires root access and modifies system files. Use at your own risk. The developers are not responsible for any damage to your device. Always create backups before using system modification tools.

## Acknowledgments

- **libsu**: For root access functionality
- **OISD**: For comprehensive blocklist
- **StevenBlack**: For unified hosts file
- **AdAway**: For community blocklist
- **Magisk**: For module system support
