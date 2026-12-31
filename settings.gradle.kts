pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // จำเป็นสำหรับไลบรารี libsu (com.github.topjohnwu.libsu:core)
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "FindX9TouchBooster"
include(":app")
