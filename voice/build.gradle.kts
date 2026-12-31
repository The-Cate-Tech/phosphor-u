// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
//
// The voice models (Moonshine, Silero VAD, Kokoro: 427 MB), as a part of their own.
// - The APK from GitHub carries them inside, as before (app/build.gradle.kts adds this
//   folder to its assets).
// - Google Play won't take an app that big in one piece, so the Play Edition's bundle
//   delivers them as an "install-time asset pack": Play installs it together with the app,
//   and the app reads the files the same way. No Play library, no download in the app.
plugins { id("com.android.asset-pack") }

assetPack {
    packName.set("voice")
    dynamicDelivery { deliveryType.set("install-time") }
}
