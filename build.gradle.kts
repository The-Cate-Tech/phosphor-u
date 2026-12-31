// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
// Kotlin 2.2 and AGP 8.13: LiteRT-LM's library is built with Kotlin 2.2, and older Kotlin can't read it.
// Phosphor Link stays on its own versions in its own repository (docs/DECISIONS.md).
plugins {
    id("com.android.application") version "8.13.2" apply false
    id("com.android.asset-pack") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.2.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.2.21" apply false
    id("app.cash.paparazzi") version "1.3.5" apply false
}
