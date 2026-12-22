import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.aboutlibraries)
}

android {
    lint {
        // Pre-existing lint debt is reported (CI lint-report artifact), not build-breaking.
        abortOnError = false
    }
    namespace = "com.phoneuse"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.terhon.vipassana"
        minSdk = 26
        targetSdk = 36
        testInstrumentationRunner = "com.phoneuse.voice.WhisperSmoke"
        versionCode = 16
        versionName = "1.0.15"
    }

    // The release key stays outside the repository: in ~/.openphoneuse/keystore.properties on the maintainer's
    // machine, or in RELEASE_* environment variables in the release workflow. A build without either stays unsigned.
    val releaseKeys = Properties().apply {
        val file = File(System.getProperty("user.home"), ".openphoneuse/keystore.properties")
        if (file.isFile) file.inputStream().use { load(it) }
        mapOf(
            "storeFile" to "RELEASE_STORE_FILE",
            "storePassword" to "RELEASE_STORE_PASSWORD",
            "keyAlias" to "RELEASE_KEY_ALIAS",
            "keyPassword" to "RELEASE_KEY_PASSWORD",
        ).forEach { (key, env) -> System.getenv(env)?.takeIf { it.isNotEmpty() }?.let { setProperty(key, it) } }
    }
    signingConfigs {
        if (releaseKeys.isNotEmpty()) create("release") {
            storeFile = file(releaseKeys.getProperty("storeFile"))
            storePassword = releaseKeys.getProperty("storePassword")
            keyAlias = releaseKeys.getProperty("keyAlias")
            keyPassword = releaseKeys.getProperty("keyPassword")
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }
    flavorDimensions += "distribution"
    productFlavors {
        create("full") {
            isDefault = true
            dimension = "distribution"
            buildConfigField("boolean", "BUNDLED_OFFLINE_MODEL", "true")
        }
        create("lite") {
            dimension = "distribution"
            buildConfigField("boolean", "BUNDLED_OFFLINE_MODEL", "false")
            ndk {
                abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            }
        }
    }

    buildTypes {
        release {
            isDebuggable = false
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        // User-facing text follows the device language (i18n/Lang); tests pin it to Korean.
        unitTests.all {
            it.systemProperty("user.language", "ko")
            it.systemProperty("user.country", "KR")
        }
    }
    // Compressed dex keeps the download small enough to attach to an email (about 75MB uncompressed).
    packaging {
        dex { useLegacyPackaging = true }
        jniLibs {
            // Compressed native libraries keep the APK smaller now that libkiwix is bundled (extracted at install).
            useLegacyPackaging = true
            // whisper and libkiwix both ship the NDK r27 libc++_shared.
            pickFirsts += "**/libc++_shared.so"
            // libkiwix/libzim only for 64-bit phones and the x86_64 emulator; 32-bit devices fall back to the Kiwix app.
            excludes += listOf("lib/armeabi-v7a/libkiwix*.so", "lib/armeabi-v7a/libzim*.so", "lib/x86/libkiwix*.so", "lib/x86/libzim*.so",
                "lib/armeabi-v7a/libc++_shared.so", "lib/x86/libc++_shared.so")
        }
    }
    androidResources {
        noCompress += listOf("task", "bin")
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

androidComponents {
    onVariants(selector().withFlavor("distribution" to "lite")) { variant ->
        variant.androidResources.ignoreAssetsPatterns.addAll("*.task", "*.bin")
    }
}

dependencies {
    implementation("com.google.mediapipe:tasks-genai:0.10.27")
    // Offline knowledge: official Kiwix libraries (libzim + libkiwix, GPLv3) to read and search ZIM archives.
    implementation("org.kiwix:libkiwix:2.7.0")
    implementation(files("libs/whisper-android-1.0.0.aar"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.text.google.fonts)
    implementation(libs.activity.compose)
    implementation(libs.fragment) // A library brings 1.1.0, too old for registerForActivityResult (release lint).
    implementation(libs.coroutines.android)
    implementation(libs.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.datastore.preferences)
    implementation(libs.lifecycle.runtime)
    implementation(libs.lifecycle.service)
    implementation("androidx.lifecycle:lifecycle-process:2.10.0")
    implementation(libs.savedstate)
    implementation(libs.exifinterface)
    implementation(libs.osmdroid)
    implementation(libs.window)
    // Place routines: geofences (Galaxy phones have Play services; without them place routines are off).
    implementation(libs.play.services.location)
    // Home-screen widgets (widget/): Glance, and WorkManager for the Today brief's background refresh.
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)
    implementation(libs.work.runtime)
    // Claude (Anthropic API key). Its Jackson Kotlin module needs kotlin-reflect at the compiler's version.
    implementation(libs.anthropic.java)
    implementation(libs.kotlin.reflect)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    // Runs the chat.db schema and its FTS queries on real SQLite in JVM tests.
    testImplementation(libs.sqlite.jdbc)
}
