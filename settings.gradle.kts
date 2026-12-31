// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
pluginManagement {
    repositories {
        google()
        // Google's mirror of Maven Central first: Central turns cloud builds away when it's
        // busy (429), which failed a build of 0.20.0. Central itself is the fallback.
        maven("https://maven-central.storage-download.googleapis.com/maven2")
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Google's mirror of Maven Central first: Central turns cloud builds away when it's
        // busy (429), which failed a build of 0.20.0. Central itself is the fallback.
        maven("https://maven-central.storage-download.googleapis.com/maven2")
        mavenCentral()
    }
}
rootProject.name = "PhosphorU"
include(":app", ":voice")
