import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    id("com.android.application")
    // Kotlin compilation is built into AGP 9 (`org.jetbrains.kotlin.android` is no longer applied);
    // only the Compose Compiler Gradle plugin is added on top.
    id("org.jetbrains.kotlin.plugin.compose")
}

// Optional release signing: create `keystore.properties` in the project root (it is git-ignored)
//   storeFile=/absolute/or/relative/path/DJ_Grom_CY.jks
//   storePassword=...
//   keyAlias=...
//   keyPassword=...
// Without the file `bundleRelease` produces an unsigned bundle (sign it in Android Studio instead).
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { stream -> load(stream) }
    }
}
val hasReleaseKeystore = keystorePropertiesFile.exists() &&
    !keystoreProperties.getProperty("storeFile").isNullOrBlank()

android {

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }
    
    
    buildTypes {
        getByName("debug") {
            isJniDebuggable = false
            // x86_64 ABI lets the debug APK run on emulators (Android Automotive OS / Android Auto AVDs).
            ndk { abiFilters += "x86_64" }
        }
        getByName("release") {
            isJniDebuggable = false
            // Signs the AAB/APK with the upload key when keystore.properties is present.
            if (hasReleaseKeystore) signingConfig = signingConfigs.getByName("release")
            // Google Play "DEX optimisation" was reported as "Low" (0% obfuscation, no R8
            // metadata, 55.7 MB uncompressed DEX): the release build shipped unminified code with
            // every unused material-icons-extended / media3 class included. R8 code shrinking +
            // obfuscation and resource shrinking are therefore on for release; the reflection /
            // WebView JavaScript bridge keep rules live in proguard-rules.pro.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Play Console warning for version code 16: "Этот объект (App Bundle) содержит нативный
            // код. Рекомендуем загрузить файл с отладочными символами..." - the only native library
            // is libandroidx.graphics.path.so (androidx.graphics:graphics-path:1.0.1, pulled in by
            // Compose) and Google ships it already stripped, so AGP reports "the native debug
            // metadata has already been stripped" and no BUNDLE-METADATA/debugsymbols entry is
            // produced. FULL is kept for future/own native code (it costs nothing here); the Play
            // message itself is advisory and does not block the release. See CHANGELOG 3.26 note.
            ndk {
                debugSymbolLevel = "FULL"
            }
        }
    }

packaging {
        jniLibs {
            useLegacyPackaging = false
        }
    }
namespace = "lradio.app"
    compileSdk = 37
    // NDK r29 (29.0.14206865) is the complete install on this machine; the AGP default pointed at a
    // half-installed 25.1.8937393 ("Unable to strip library ... missing strip tool for ABI").
    // The NDK toolchain is only used to strip the prebuilt libandroidx.graphics.path.so.
    ndkVersion = "29.0.14206865"

    defaultConfig {
        applicationId = "lradio.app"
        // Google Play requires minSdk 24+ for its automatic protection (Play Console rejects an
        // App Bundle with minSdk 21: "SDK 24 or later is required").
        minSdk = 24
        targetSdk = 37
        // Bump for Play Console uploads
        // Bump for Play Console upload
        // 15: safe WebView SSL error handler (Play rejected version code 14)
        // 16: R8 (minify + obfuscate + shrink resources) for the release bundle + App Links
        //     domain verification (autoVerify + /.well-known/assetlinks.json)
        // 17: Android Auto fixes for "Auto App Quality Guidelines: App doesn't perform as expected"
        //     (voice playFromSearch, car search, media resumption, mediaId kept on metadata updates)
        // 18: browsable "Live Radio" folder in the library root (the car media apps build their
        //     tabs from browsable root children - with only playable leaves they showed
        //     "Media isn't available for this list")
        // 19: the car library also exposes the public Mix Shows and Top 40 sections (EP-1: the car
        //     experience must match the app / its Play listing)
        // 20: live stream URL fallback (Shoutcast port blocked -> HTTPS 8443 endpoint of the site)
        // 21: AAOS own-screen criteria (launcher hidden on automotive, no animations/marquee, white
        //     car icons) + Android Automotive OS screenshots for the Play listing (EP-4)
        // 22: audio focus + wake mode/wake lock in the player (Play: "unable to produce audio in
        //     the Android Auto environment")
        // 23: Mix Shows / Podcasts like the site (only mixes with a file; archived ones hidden),
        //     Podcast item in the menu, admin "Update Base" / "Update podcast"
        // 24: cover priority - site cover database first, then internet (iTunes/Deezer), then placeholder
        // 25: role label on the account page + level refreshed from the site
        // 26: "Resident DJ" is the same role as "Pro" (level 2) - no extra access level
// 27: admin panel like the site - grouped user bar (Messaging / Audio Base / Status), new sections
//     "Upload Mix", "Upload tracks", "Server"; AdminApi now calls the ROOT admin_tools.php (the
//     /new/ copy is older and misses sections like track_upload)
// 28: podcast mix player like the site (icons, Waves signature seek bar, mix comments), no archive
//     counter on MixShows/Podcast; mix playback fixed (session media id + no queue clearing)
// 29: site night veil by time of day (night-veil gradient), Podcast list like Top 40 (no dates),
//     mix page: full cover, icon back, mp3 length before play, share preview card, new comments UI
// 30: night darkening on EVERY page (app root background, Battle, Chat, Privacy policy, splash) and
//     on the player bar + EQ panel (site .player-panel::after / .eq-panel::after night wash)
// 31: Resident DJ (level 2) panel - edit the pinned mixshow (description + logo), upload a mix
//     (chunked mp3 -> mix_apply), comments and Listeners; admin binds mixshows to the DJ in Users
// 32: load fix - ambient/weather animations run on one shared 15 fps clock read in the draw phase
//     (the app used to redraw the whole window at 60 fps while idle); EQ bars idle when paused
// 33: page background continues the player bar colour and the ambient glow fades in from the top
//     (no visible step between the player, the background and the content)
// 34: mixshow page fixes - mojibake ("A with a line" instead of "·", "â†" instead of the back arrow),
//     back as an icon, shared PageBackgroundBrush on every page with its own background
        versionCode = 34
        versionName = "1.3.12"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters += setOf("arm64-v8a", "armeabi-v7a")
        }
    }

    lint {
        // Dependency-upgrade nags (newer library/target/Gradle versions, ChromeOS x86 ABI) and
        // KTX style suggestions are not code problems - keep the report focused on real issues.
        disable += setOf(
            "GradleDependency",
            "OldTargetApi",
            "AndroidGradlePluginVersion",
            "ChromeOsAbiSupport",
            "UseKtx",
        )
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // NOTE: with Kotlin 2.0+ the Compose compiler version comes from
    // `org.jetbrains.kotlin.plugin.compose` (see root build.gradle.kts), so
    // `composeOptions { kotlinCompilerExtensionVersion = ... }` is no longer used.

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

// AGP 9 built-in Kotlin: `android.kotlinOptions {}` is gone, compiler options live here.
kotlin {
    jvmToolchain(17)
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4")
    // WindowCompat, WindowInsetsControllerCompat
    implementation("androidx.core:core-ktx:1.13.1")

    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("io.coil-kt:coil-compose:2.6.0")
    implementation("io.coil-kt:coil-gif:2.6.0")
    implementation("com.google.android.material:material:1.12.0")

    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-session:1.4.1")
    // NOTE: media3-session-legacy is NOT published in Google Maven/MavenCentral; keep only media3-session.
    // Legacy (MediaBrowserCompat/MediaControllerCompat) clients such as Android Auto/Gearhead
    implementation("androidx.media3:media3-ui:1.4.1")

    implementation("com.google.guava:guava:33.0.0-android")

    // Avatar selection/cropping is implemented via standard Android intents (no extra deps)

    debugImplementation("androidx.compose.ui:ui-tooling")

    // Instrumented checks for the Android Auto media library (MediaBrowser <-> RadioService).
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.media3:media3-session:1.4.1")
    // MediaBrowserCompat / MediaControllerCompat: the legacy protocol Android Auto really uses.
    androidTestImplementation("androidx.media:media:1.7.0")
}
