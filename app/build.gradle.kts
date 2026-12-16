plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    
    
    buildTypes {
        getByName("debug") {
            isJniDebuggable = false
        }
        getByName("release") {
            isJniDebuggable = false
        }
    }

packaging {
        jniLibs {
            useLegacyPackaging = false
        }
    }
namespace = "lradio.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "lradio.app"
        minSdk = 21
        targetSdk = 35
        // Bump for Play Console uploads
        // Bump for Play Console upload
        versionCode = 38
        versionName = "1.0.37"

        ndk {
            abiFilters += setOf("arm64-v8a", "armeabi-v7a")
        }
    }

    lint {
        // Dependency-upgrade nags (newer library/target versions, ChromeOS x86 ABI, autoboxing
        // style hints) are not code problems - keep the report focused on real issues.
        disable += setOf("GradleDependency", "OldTargetApi", "ChromeOsAbiSupport", "AutoboxingStateCreation")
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

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    jvmToolchain(17)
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
}
