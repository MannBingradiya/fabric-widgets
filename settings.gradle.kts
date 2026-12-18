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
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "WidgetsApp"
include(":app")
include(":core-fabric")
include(":core-data")
include(":core-network")
include(":core-design")
include(":feature")
include(":widgets")
// Debug-only sandbox for spikes S1–S8 (PLAN_01 F4). Never in release; delete after v0.5.
include(":spike")
 