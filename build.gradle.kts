plugins {
    // AGP 9.5 supports compileSdk 37 (Android 17) and needs Gradle 9.6+ / JDK 17.
    id("com.android.application") version "9.5.3" apply false
    // Since AGP 9.0 Kotlin support is built in (KGP 2.2.10 by default), so the
    // `org.jetbrains.kotlin.android` plugin is no longer applied at all.
    // The Compose Compiler Gradle plugin is still required; declaring it with a
    // version >= 2.2.10 also aligns the Kotlin Gradle plugin to that version.
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10" apply false
}
