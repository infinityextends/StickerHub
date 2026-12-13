pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "StickerHub"
include(
    ":app",
    ":core-domain",
    ":core-data",
    ":core-media",
    ":core-import",
    ":core-backup",
    ":feature-library",
    ":feature-settings",
    ":keyboard-ime"
)
