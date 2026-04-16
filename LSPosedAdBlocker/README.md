# LSPosed AdBlocker

A powerful LSPosed module that removes ads directly from app UI at runtime, eliminating ads that cannot be blocked via DNS or VPN.

## Features

### 🎯 **Runtime Hooking**
- **Ad SDK Interception**: Hooks into major ad SDKs (Google Ads, Facebook Audience Network, Unity Ads, AppLovin, etc.)
- **Method Blocking**: Blocks `loadAd()`, `showAd()`, `getAdView()` and other ad-related methods
- **Safe Returns**: Returns null or empty views instead of ads to prevent crashes

### 🎨 **UI Manipulation**
- **Dynamic Detection**: Detects ad views by ID patterns, class names, and content descriptions
- **Smart Removal**: Uses `setVisibility(GONE)` and `removeView()` for clean ad removal
- **Layout Scanning**: Recursively scans view hierarchies for hidden ads

### 🧠 **Smart Detection**
- **Pattern Matching**: Detects views with ad-related IDs and class names
- **Aspect Ratio Analysis**: Identifies suspicious view dimensions (320x50, 728x90, etc.)
- **ML Integration**: Optional ML Kit-based object detection for unknown ads
- **Overlay Detection**: Identifies clickable overlays and full-screen interstitials

### 📱 **App Compatibility**
- **Universal Support**: Works on most Android apps automatically
- **Per-App Control**: Enable/disable blocking for individual apps
- **Crash Prevention**: Safe hooks with comprehensive try-catch blocks
- **Whitelist Support**: Exclude specific apps from blocking

### ⚡ **Performance**
- **Minimal Overhead**: Optimized hook initialization and lazy loading
- **Efficient Caching**: Caches detection results to avoid repeated processing
- **Background Processing**: Non-blocking UI operations

### 🎛️ **Control Panel**
- **Modern UI**: Material Design 3 interface with dark mode support
- **App Management**: List all installed apps with blocking toggle
- **Real-time Stats**: Shows ads blocked and hooks triggered
- **Search & Filter**: Quickly find specific apps
- **Export Logs**: Share blocking statistics and logs

### 🛡️ **Safety Features**
- **Non-Destructive**: Doesn't break core app functionality
- **Graceful Fallbacks**: Continues working even if individual hooks fail
- **Backup Mechanisms**: Multiple detection methods ensure reliability
- **Debug Mode**: Detailed logging for troubleshooting

## Installation

### Prerequisites
- **Rooted Android device**
- **LSPosed Framework** installed
- **Android 7.0+** (API level 24+)

### Steps
1. Download the latest `LSPosedAdBlocker.zip`
2. Install via LSPosed Manager
3. Grant necessary permissions
4. Reboot device
5. Open AdBlocker app to configure

## Configuration

### Basic Setup
1. **Enable Blocking**: Toggle blocking for desired apps
2. **Select Ad Types**: Choose which ad types to block (banners, interstitials, native, video)
3. **ML Detection**: Enable/disable machine learning detection
4. **Notifications**: Configure blocking notifications

### Advanced Settings
- **Debug Mode**: Enable detailed logging
- **Auto-update**: Automatic pattern updates
- **Whitelist**: Exclude specific apps
- **Performance Tuning**: Adjust detection sensitivity

## Supported Ad SDKs

### Primary SDKs
- **Google AdMob**: Full support for all ad formats
- **Facebook Audience Network**: Complete SDK hooking
- **Unity Ads**: Video and interstitial blocking
- **AppLovin**: Banner and interstitial support
- **AdColony**: Video ad blocking
- **Vungle**: Full SDK integration
- **Chartboost**: Interstitial and rewarded ads

### Detection Methods
- **Method Hooking**: Intercepts SDK method calls
- **View Analysis**: Scans for ad view patterns
- **Layout Inspection**: Analyzes view hierarchies
- **ML Detection**: Machine learning object detection

## Technical Details

### Hook Architecture
```kotlin
// Example: Hooking Google AdMob
XposedHelpers.findAndHookMethod(
    "com.google.android.gms.ads.AdView",
    lpparam.classLoader,
    "loadAd",
    AdRequest::class.java,
    object : XC_MethodHook() {
        override fun beforeHookedMethod(param: MethodHookParam) {
            param.result = null // Block the ad
        }
    }
)
```

### Detection Algorithms
- **Pattern Matching**: Regex-based ID and class name detection
- **Heuristics**: Aspect ratio and position analysis
- **Machine Learning**: TensorFlow Lite model for visual detection
- **Behavioral Analysis**: Click pattern and overlay detection

### Performance Optimizations
- **Lazy Loading**: Hooks initialized only when needed
- **Caching**: Detection results cached for performance
- **Background Processing**: Heavy operations offloaded to background threads
- **Memory Management**: Efficient bitmap handling and cleanup

## Troubleshooting

### Common Issues

#### Ads Still Showing
1. **Check App Status**: Ensure the app is enabled in AdBlocker
2. **Verify LSPosed**: Make sure LSPosed is properly installed
3. **Restart App**: Force restart the target app
4. **Check Logs**: Enable debug mode and check logs

#### App Crashes
1. **Disable ML**: Turn off ML detection if causing issues
2. **Whitelist App**: Add problematic app to whitelist
3. **Update Module**: Ensure you have the latest version
4. **Report Issue**: Share logs for troubleshooting

#### Performance Issues
1. **Reduce Scope**: Disable blocking for less important apps
2. **Clear Cache**: Clear detection cache in settings
3. **Disable ML**: Turn off machine learning detection
4. **Check Logs**: Look for performance bottlenecks

### Debug Mode
Enable debug mode to get detailed logs:
```bash
adb logcat | grep AdBlocker
```

## Development

### Building from Source
```bash
git clone https://github.com/your-repo/LSPosedAdBlocker.git
cd LSPosedAdBlocker
./gradlew assembleDebug
```

### Project Structure
```
LSPosedAdBlocker/
├── src/main/java/com/lsposed/adblocker/
│   ├── MainHook.kt              # Main LSPosed hook entry point
│   ├── ui/                     # UI components
│   │   ├── MainActivity.kt
│   │   ├── adapter/
│   │   └── viewmodel/
│   ├── data/                    # Data models and preferences
│   ├── utils/                   # Utility classes
│   └── service/                # Background services
├── src/main/res/               # Android resources
└── build.gradle.kts            # Build configuration
```

### Contributing
1. Fork the repository
2. Create feature branch
3. Make changes with proper testing
4. Submit pull request with description

## Changelog

### v1.0.0 (2024-04-16)
- Initial release
- Runtime hooking for major ad SDKs
- UI manipulation and smart detection
- ML-based ad detection
- Modern Material Design 3 UI
- Per-app control and statistics
- Comprehensive logging and debugging

## Compatibility

### Android Versions
- **Android 7.0+** (API level 24+)
- **Recommended**: Android 10+ (API level 29+)

### LSPosed Versions
- **LSPosed v1.8+** recommended
- **Zygisk**: Required for optimal performance

### Device Requirements
- **Root access**: Required for LSPosed
- **RAM**: 2GB+ recommended for ML detection
- **Storage**: 50MB for module and cache

## License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

## Support

### Community
- **GitHub Issues**: Report bugs and request features
- **XDA Forums**: Community discussion and support
- **Telegram**: Join our support group

### Contributing
- **Bug Reports**: Use GitHub issue template
- **Feature Requests**: Describe use case clearly
- **Code Contributions**: Follow coding standards

## Acknowledgments

- **LSPosed Team**: For the awesome hooking framework
- **ML Kit Team**: For object detection capabilities
- **Community**: For testing and feedback

---

**LSPosed AdBlocker** - Runtime ad blocking for a cleaner Android experience.
