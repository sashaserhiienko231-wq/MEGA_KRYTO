# Contributing to System AdBlocker

We welcome contributions to System AdBlocker! This document provides guidelines for contributing to the project.

## Table of Contents

- [Getting Started](#getting-started)
- [Development Setup](#development-setup)
- [Code Style](#code-style)
- [Submitting Changes](#submitting-changes)
- [Bug Reports](#bug-reports)
- [Feature Requests](#feature-requests)
- [Testing](#testing)
- [Documentation](#documentation)
- [Community](#community)

## Getting Started

### Prerequisites

- **Android Studio**: Latest version recommended
- **Java**: JDK 17 or higher
- **Git**: For version control
- **Android Device**: For testing (rooted device recommended)
- **Magisk**: For testing root features

### Fork and Clone

1. Fork the repository on GitHub
2. Clone your fork locally:
   ```bash
   git clone https://github.com/your-username/systemadblocker.git
   cd systemadblocker
   ```

3. Add upstream remote:
   ```bash
   git remote add upstream https://github.com/systemadblocker/systemadblocker.git
   ```

## Development Setup

### Build the Project

1. Open the project in Android Studio
2. Sync Gradle files
3. Build the project:
   ```bash
   ./gradlew build
   ```

### Run Tests

```bash
./gradlew test
./gradlew connectedAndroidTest
```

### Install Debug APK

```bash
./gradlew installDebug
```

## Code Style

### Kotlin Style Guide

Follow the official [Kotlin coding conventions](https://kotlinlang.org/docs/coding-conventions.html).

### Android Style Guide

Follow the official [Android code style guidelines](https://source.android.com/setup/contribute/code-style).

### Specific Rules

- **Indentation**: 4 spaces (no tabs)
- **Line Length**: Maximum 120 characters
- **Naming**: Use descriptive names
- **Comments**: Document public APIs and complex logic
- **Imports**: Organize imports alphabetically

### Example Code Style

```kotlin
class AdBlockerService : Service() {
    
    companion object {
        private const val TAG = "AdBlockerService"
        private const val NOTIFICATION_ID = 1001
    }
    
    private lateinit var binder: AdBlockerBinder
    
    override fun onCreate() {
        super.onCreate()
        binder = AdBlockerBinder()
        Timber.d("$TAG: Service created")
    }
    
    private inner class AdBlockerBinder : Binder() {
        fun getService(): AdBlockerService = this@AdBlockerService
    }
}
```

## Submitting Changes

### Branch Strategy

- **main**: Stable releases
- **develop**: Development branch
- **feature/xxx**: New features
- **bugfix/xxx**: Bug fixes
- **hotfix/xxx**: Critical fixes

### Commit Messages

Follow the [Conventional Commits](https://www.conventionalcommits.org/) specification:

```
feat: Add AI-powered visual ad detection
fix: Resolve VPN connection stability issue
docs: Update installation guide
refactor: Optimize memory usage in AI module
test: Add unit tests for root manager
```

### Pull Request Process

1. **Create Branch**: From `develop` branch
2. **Make Changes**: Follow code style guidelines
3. **Test Changes**: Ensure all tests pass
4. **Update Documentation**: Update relevant docs
5. **Submit PR**: With descriptive title and description
6. **Code Review**: Address reviewer feedback
7. **Merge**: After approval

### Pull Request Template

```markdown
## Description
Brief description of changes

## Type
- [ ] Bug fix
- [ ] New feature
- [ ] Breaking change
- [ ] Documentation update

## Testing
- [ ] Unit tests pass
- [ ] Integration tests pass
- [ ] Manual testing completed

## Checklist
- [ ] Code follows style guidelines
- [ ] Self-review completed
- [ ] Documentation updated
- [ ] Tests added/updated
- [ ] No breaking changes (or documented)
```

## Bug Reports

### Before Reporting

1. **Search existing issues**: Check if already reported
2. **Check latest version**: Ensure issue exists in latest version
3. **Reproduce**: Confirm you can reproduce the issue

### Bug Report Template

```markdown
**Bug Description**
Clear description of the bug

**Steps to Reproduce**
1. Go to...
2. Click on...
3. See error

**Expected Behavior**
What should happen

**Actual Behavior**
What actually happens

**Environment**
- Device: [e.g., Pixel 6]
- Android Version: [e.g., Android 13]
- App Version: [e.g., 1.0.0]
- Root Status: [e.g., Magisk 25.2]

**Additional Context**
Logs, screenshots, or other relevant information
```

## Feature Requests

### Before Requesting

1. **Search existing issues**: Check if already requested
2. **Check roadmap**: See if planned for future release
3. **Consider scope**: Ensure feature fits project scope

### Feature Request Template

```markdown
**Feature Description**
Clear description of the feature

**Problem Statement**
What problem does this solve?

**Proposed Solution**
How should this be implemented?

**Alternatives Considered**
Other approaches considered

**Additional Context**
Any additional information or context
```

## Testing

### Unit Tests

Write unit tests for new functionality:

```kotlin
@Test
fun `test ad blocking functionality`() {
    // Given
    val adBlocker = AdBlocker()
    
    // When
    val result = adBlocker.blockAd("example.com")
    
    // Then
    assertTrue(result)
}
```

### Integration Tests

Test module interactions:

```kotlin
@Test
fun `test AI and VPN module integration`() {
    // Given
    val aiModule = AIModule()
    val vpnModule = VPNModule()
    
    // When
    aiModule.startDetection()
    vpnModule.startFiltering()
    
    // Then
    assertTrue(aiModule.isActive())
    assertTrue(vpnModule.isActive())
}
```

### Manual Testing

Test on real devices:
- **Rooted devices**: Test root functionality
- **Non-rooted devices**: Test fallback functionality
- **Different Android versions**: Test compatibility
- **Different devices**: Test performance

## Documentation

### Code Documentation

- Document public APIs with KDoc
- Add inline comments for complex logic
- Update README.md for new features

### README Updates

Update README.md when:
- Adding new features
- Changing requirements
- Updating installation instructions
- Changing API

### API Documentation

Document new APIs in:
- **Code comments**: KDoc documentation
- **API docs**: External documentation
- **Examples**: Usage examples

## Community

### Communication Channels

- **GitHub Issues**: Bug reports and feature requests
- **GitHub Discussions**: General discussion
- **Discord**: Real-time chat (link in README)
- **Email**: security@systemadblocker.dev (security issues only)

### Code of Conduct

Be respectful and professional:
- **No harassment**: Treat everyone with respect
- **No discrimination**: No discrimination of any kind
- **Constructive feedback**: Provide helpful, constructive feedback
- **Professional behavior**: Maintain professional conduct

### Getting Help

- **Documentation**: Check existing documentation first
- **Issues**: Search existing issues before creating new ones
- **Discussions**: Use GitHub Discussions for questions
- **Maintainers**: Tag maintainainers for urgent issues

## Release Process

### Version Bumping

Update version in:
- `app/build.gradle.kts`
- `AIAdDetector/build.gradle.kts`
- `LSPosedAdBlocker/module.gradle.kts`
- `CHANGELOG.md`

### Release Checklist

- [ ] All tests pass
- [ ] Documentation updated
- [ ] CHANGELOG.md updated
- [ ] Version numbers updated
- [ ] Release notes prepared
- [ ] Security review completed

### Release Types

- **Major**: Breaking changes (2.0.0)
- **Minor**: New features (1.1.0)
- **Patch**: Bug fixes (1.0.1)
- **Pre-release**: Alpha/Beta/RC (1.0.0-alpha1)

## Recognition

### Contributors

All contributors are recognized in:
- **README.md**: Contributors section
- **CHANGELOG.md**: Release notes
- **GitHub**: Automatic contributor tracking

### Types of Contributions

- **Code**: Bug fixes, features, refactoring
- **Documentation**: README, docs, examples
- **Testing**: Unit tests, integration tests
- **Design**: UI/UX improvements
- **Translation**: Localization support
- **Community**: Support, moderation

## Security

### Security Issues

- **Do not** report security issues in public
- **Email**: security@systemadblocker.dev
- **Private**: Use private communication for security issues
- **Responsible**: Follow responsible disclosure

### Security Guidelines

- **Review code**: Security review for all changes
- **Dependencies**: Keep dependencies updated
- **Permissions**: Minimize required permissions
- **Data**: Protect user data

## Licensing

### Code Contributions

- **MIT License**: All contributions under MIT license
- **Copyright**: Retain original copyright
- **Attribution**: Proper attribution for reused code

### Third-party Code

- **Compatible**: Ensure compatible licenses
- **Attribution**: Proper attribution required
- **Documentation**: Document third-party usage

## Questions?

### Getting Help

- **Documentation**: Check existing docs first
- **Issues**: Search existing issues
- **Discussions**: Use GitHub Discussions
- **Maintainers**: Tag for urgent issues

### Contact Information

- **Maintainers**: Listed in README.md
- **Email**: maintainer@systemadblocker.dev
- **Discord**: Link in README.md

---

Thank you for contributing to System AdBlocker! Your contributions help make this project better for everyone.
