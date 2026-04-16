# LSPosed AdBlocker - Build & Installation Guide

This guide covers building the LSPosed AdBlocker module from source and installing it on your device.

## Prerequisites

### Development Environment
- **Android Studio** or **VS Code** with Android extensions
- **JDK 8+** (Java Development Kit)
- **Android SDK** (API level 34)
- **Git** for cloning the repository

### Build Tools
- **Gradle 8.0+**
- **Kotlin 1.9.10+**
- **Android Gradle Plugin 8.1.4+**

### Device Requirements
- **Rooted Android device**
- **LSPosed Framework** installed
- **Android 7.0+** (API level 24+)

## Building from Source

### 1. Clone Repository
```bash
git clone https://github.com/your-repo/LSPosedAdBlocker.git
cd LSPosedAdBlocker
```

### 2. Configure Environment
```bash
# Set ANDROID_HOME environment variable
export ANDROID_HOME=/path/to/android/sdk
export PATH=$PATH:$ANDROID_HOME/tools:$ANDROID_HOME/platform-tools

# Accept SDK licenses
yes | $ANDROID_HOME/tools/bin/sdkmanager --licenses
```

### 3. Build Module
```bash
# Clean build
./gradlew clean

# Build debug version
./gradlew assembleDebug

# Build release version (requires signing)
./gradlew assembleRelease
```

### 4. Locate APK
After successful build, the APK will be located at:
```
build/outputs/apk/debug/LSPosedAdBlocker-debug.apk
```

## Installation

### Method 1: LSPosed Manager (Recommended)
1. Open **LSPosed Manager**
2. Go to **Modules** tab
3. Click **+** button
4. Select the built APK file
5. Grant necessary permissions
6. Reboot device

### Method 2: ADB Installation
```bash
# Install via ADB
adb install LSPosedAdBlocker-debug.apk

# Reboot device
adb reboot
```

### Method 3: Manual Installation
1. Transfer APK to device
2. Enable **Unknown Sources** in settings
3. Install APK manually
4. Open LSPosed Manager
5. Enable the module
6. Reboot device

## Configuration

### Initial Setup
1. Open **LSPosed AdBlocker** app
2. Grant **Storage Permission**
3. Review **App List**
4. Enable blocking for desired apps
5. Configure **Detection Settings**

### Module Scope Configuration
1. Open **LSPosed Manager**
2. Go to **Modules** tab
3. Select **LSPosed AdBlocker**
4. Configure **Scope** (select apps to hook)
5. Save and reboot

## Troubleshooting

### Build Issues

#### Gradle Sync Fails
```bash
# Clean and retry
./gradlew clean
./gradlew build --refresh-keys

# Check Gradle wrapper
./gradlew --version
```

#### Missing Dependencies
```bash
# Force refresh dependencies
./gradlew build --refresh-dependencies

# Clear Gradle cache
rm -rf ~/.gradle/caches
```

#### Compilation Errors
- Check **Android SDK** installation
- Verify **JDK** version compatibility
- Ensure **build.gradle.kts** configurations are correct

### Installation Issues

#### Module Not Showing in LSPosed
1. Verify **APK signature** (debug vs release)
2. Check **LSPosed version** compatibility
3. Ensure **proper installation** via LSPosed Manager
4. Reboot device

#### Hooks Not Working
1. Check **Module Scope** configuration
2. Verify **Target Apps** are selected
3. Enable **Debug Mode** for logs
4. Check **logcat** for errors

#### App Crashes
1. Add problematic app to **whitelist**
2. Disable **ML Detection** if enabled
3. Check **logcat** for crash details
4. Report issue with logs

## Advanced Configuration

### Custom Hook Patterns
Edit `MainHook.kt` to add new ad SDK patterns:

```kotlin
private val AD_SDK_PATTERNS = mapOf(
    "com.new.ad.sdk" to listOf(
        "loadAd",
        "showAd",
        "getAdView"
    )
)
```

### ML Detection Tuning
Adjust detection sensitivity in `MLAdDetector.kt`:

```kotlin
private val SUSPICIOUS_CONFIGS = listOf(
    SuspiciousConfig(6.4f, "bottom", "small", 0.8f)  // Adjust confidence
)
```

### Performance Optimization
- Enable **lazy loading** for hooks
- Adjust **cache size** in preferences
- Disable **ML detection** on low-end devices

## Debugging

### Enable Debug Logging
```kotlin
// In PreferencesManager.kt
fun setDebugMode(enabled: Boolean) {
    sharedPreferences.edit { putBoolean(KEY_DEBUG_MODE, enabled) }
}
```

### View Logs
```bash
# Filter AdBlocker logs
adb logcat | grep "AdBlocker"

# View LSPosed logs
adb logcat | grep "LSPosed"
```

### Performance Monitoring
```bash
# Monitor memory usage
adb shell dumpsys meminfo com.lsposed.adblocker

# Monitor CPU usage
adb shell top | grep adblocker
```

## Release Preparation

### Signing APK
```bash
# Generate keystore
keytool -genkey -v -keystore release.keystore -alias adblocker -keyalg RSA -keysize 2048 -validity 10000

# Sign APK
jarsigner -verbose -sigalg SHA1withRSA -digestalg SHA1 -keystore release.keystore app-release-unsigned.apk adblocker

# Align APK
zipalign -v 4 app-release-unsigned.apk LSPosedAdBlocker-release.apk
```

### Version Management
Update version in `build.gradle.kts`:
```kotlin
defaultConfig {
    versionCode = 2
    versionName = "1.1.0"
}
```

## Contributing

### Code Style
- Follow **Kotlin coding conventions**
- Use **meaningful variable names**
- Add **proper documentation**
- Include **error handling**

### Testing
- Test on **multiple Android versions**
- Verify **hook stability**
- Check **performance impact**
- Test **edge cases**

### Pull Request Process
1. Fork repository
2. Create feature branch
3. Make changes with tests
4. Submit pull request
5. Include **detailed description**

## Support

### Common Issues
- **Build failures**: Check dependencies and SDK setup
- **Installation problems**: Verify LSPosed framework
- **Hook issues**: Check module scope and logs
- **Performance**: Adjust settings and cache

### Getting Help
- **GitHub Issues**: Report bugs with logs
- **XDA Forums**: Community support
- **Discord**: Real-time help
- **Documentation**: Check guides and wiki

---

**Happy coding!** 🚀
