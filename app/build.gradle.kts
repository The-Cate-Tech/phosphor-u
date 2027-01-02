// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    // the README's screenshots, drawn from the real screens on a computer (Screenshots.kt)
    id("app.cash.paparazzi")
}

// the same release key as Phosphor Link (README.md, Signing): keystore.properties here,
// or the release build's secrets on GitHub
val signing = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
    System.getenv("PHOSPHOR_KEYSTORE")?.let { setProperty("storeFile", it) }
    System.getenv("PHOSPHOR_KEYSTORE_PASSWORD")?.let { setProperty("storePassword", it) }
    System.getenv("PHOSPHOR_KEY_ALIAS")?.let { setProperty("keyAlias", it) }
    System.getenv("PHOSPHOR_KEY_PASSWORD")?.let { setProperty("keyPassword", it) }
}

android {
    namespace = "org.catetech.phosphor.u"
    // built against Android 15's SDK and targeting Android 16: nothing of 16's own is used, and
    // the screenshot tests' drawing library (Paparazzi 1.3.5) stops at 15 (docs/DECISIONS.md)
    compileSdk = 35
    ndkVersion = "27.2.12479018"

    defaultConfig {
        applicationId = "org.catetech.phosphor.u"
        minSdk = 31
        targetSdk = 36  // Android 16: Google Play takes nothing older from a new app (docs/DECISIONS.md)
        versionCode = 2201  // only ever goes up: Android refuses an update with a lower one (docs/DECISIONS.md)
        versionName = "0.22.1"
        ndk { abiFilters += "arm64-v8a" }  // phones; the voice and engines ship arm64 only
        externalNativeBuild {
            cmake {
                arguments += listOf("-DCMAKE_BUILD_TYPE=Release", "-DANDROID_STL=c++_shared")
                System.getenv("LLAMA_SRC")?.let { arguments += "-DLLAMA_SRC=$it" }
            }
        }
    }
    // Two editions from one source (docs/DECISIONS.md, Two editions):
    //   direct  the APK on GitHub: everything inside, nothing of Google's needed
    //   play    Google Play: its own app ID, so both can be on one phone; the voice in an asset
    //           pack; the model list and the reporting Play's rules ask for (src/play)
    flavorDimensions += "edition"
    productFlavors {
        create("direct") { dimension = "edition" }
        create("play") {
            dimension = "edition"
            applicationIdSuffix = ".play"
            // where "Report" on an answer can send it, if you choose to: your support address
            buildConfigField("String", "REPORT_EMAIL", "\"${(findProperty("phosphor.reportEmail") as String?).orEmpty()}\"")
        }
    }
    // the voice: inside the APK for direct (and for a Play debug build, to try on a phone);
    // the Play bundle gets it as the asset pack instead
    sourceSets.getByName("direct").assets.srcDir("../voice/src/main/assets")
    sourceSets.create("playDebug").assets.srcDir("../voice/src/main/assets")
    assetPacks += ":voice"

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    signingConfigs {
        if (signing.getProperty("storeFile") != null) {
            create("release") {
                storeFile = file(signing.getProperty("storeFile"))
                storePassword = signing.getProperty("storePassword")
                keyAlias = signing.getProperty("keyAlias")
                keyPassword = signing.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        release {
            // the APK from GitHub is not shrunk: LiteRT-LM and sherpa-onnx reach their classes by
            // name. The Play Edition's release is (androidComponents, below), with these rules
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-play.pro")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true  // the version on the About line
    }
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        jniLibs.useLegacyPackaging = false  // the models are mapped straight from the APK
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {  // Robolectric fetches Android's own classes itself: from the same mirror
            it.systemProperty("robolectric.dependency.repo.id", "maven-central-mirror")
            it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
            // -Pphosphor.store: the screenshots drawn at Google Play's size (scripts/play-graphics.sh)
            (findProperty("phosphor.store") as String?)?.let { v -> it.systemProperty("phosphor.store", v) }
        }
    }
    androidResources { noCompress += listOf("onnx", "bin", "txt") }
}

// The privacy policy travels inside the app, word for word the one published with the source
// (PRIVACY.md at the top): Google Play wants it in the app as well as on the listing, and a
// copy made by hand would drift. Shown by ui/Policy.kt.
abstract class PrivacyPolicyAsset : DefaultTask() {
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val policy: RegularFileProperty
    @get:OutputDirectory abstract val assets: DirectoryProperty
    @TaskAction fun copy() {
        val dir = assets.get().asFile
        dir.deleteRecursively(); dir.mkdirs()
        policy.get().asFile.copyTo(dir.resolve("PRIVACY.md"))
    }
}
val privacyPolicyAsset = tasks.register<PrivacyPolicyAsset>("privacyPolicyAsset") {
    policy.set(rootProject.layout.projectDirectory.file("PRIVACY.md"))
}
androidComponents {
    // Google Play measures how much of an app's code has been shrunk, optimised and renamed, and
    // from 15 February 2027 asks 25 % of each of an app with more than 10 MB of it; this one
    // has 29 MB (docs/play/release.md). So the Play Edition's release goes through R8, with
    // what must keep its name listed in proguard-play.pro. Only that one: the APK from GitHub
    // and every debug build stay as they are.
    beforeVariants(selector().withName("playRelease")) { it.isMinifyEnabled = true }
    onVariants { variant -> variant.sources.assets?.addGeneratedSourceDirectory(privacyPolicyAsset, PrivacyPolicyAsset::assets) }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    // the second engine: Google's LiteRT-LM (Apache-2.0), .litertlm models on CPU or GPU
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.16.1")
    // Moonshine, Silero VAD and Kokoro on the phone: sherpa-onnx (Apache-2.0), fetched by
    // scripts/fetch-u-parts.sh
    implementation(files("libs/sherpa-onnx-1.13.8.aar"))

    // Ask a file: the text of a PDF (Apache-2.0), in Java
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    // PdfBox asks for Bouncy Castle 1.72, which has known holes: the fixed one instead
    implementation("org.bouncycastle:bcprov-jdk15to18:1.87")
    implementation("org.bouncycastle:bcpkix-jdk15to18:1.87")
    implementation("org.bouncycastle:bcutil-jdk15to18:1.87")

    testImplementation("junit:junit:4.13.2")
    // the sprite model's steps against the real model, when it's there (PixelTest.kt)
    testImplementation("com.microsoft.onnxruntime:onnxruntime:1.28.0")
    // the ViewModel, run whole on a computer (tests only: never in the app)
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}
