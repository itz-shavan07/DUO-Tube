pluginManagement {
    includeBuild("build-logic")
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
        // Rustls Android verifier component required by Matrix Rust SDK's TLS backend.
        maven("https://github.com/rustls/rustls-platform-verifier/raw/maven-archive/android-release-support/maven/") {
            content { includeGroup("org.rustls") }
        }
        maven("https://jitpack.io") {
            content { includeGroupByRegex("com\\.github\\..*") }
        }
    }
}

rootProject.name = "DUO"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include(":app")
include(":desktopApp")
include(":chat-matrix")

include(":core:model")
include(":core:common")
include(":core:designsystem")
include(":core:ui")
include(":core:navigation")
include(":core:database")
include(":core:datastore")
include(":core:extractor")
include(":core:data")
include(":core:download")
include(":core:media")
include(":core:downloadsheet")
include(":core:playerui")
include(":core:ytdlp")
include(":core:analytics")

include(":feature:home")
include(":feature:search")
include(":feature:video")
include(":feature:library")
include(":feature:player")
include(":feature:browser")
include(":feature:settings")
include(":feature:tools")
