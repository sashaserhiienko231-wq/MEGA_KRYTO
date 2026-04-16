dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
        maven { url = uri("https://maven.google.com") }
    }
}

rootProject.name = "SystemAdBlocker"
include(":app")
include(":AIAdDetector")
include(":LSPosedAdBlocker")

// Configure module directories
project(":AIAdDetector").projectDir = file("AIAdDetector")
project(":LSPosedAdBlocker").projectDir = file("LSPosedAdBlocker")
