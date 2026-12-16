plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    // Compose Compiler Gradle plugin: required since Kotlin 2.0 (replaces composeOptions.kotlinCompilerExtensionVersion).
    // Also makes Android Studio's "Composable function call without Compose plugin" inspection go away.
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
}
