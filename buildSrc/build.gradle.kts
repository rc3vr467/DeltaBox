plugins {
    `java-gradle-plugin`
    `kotlin-dsl`
}

apply(from = "../repositories.gradle.kts")

dependencies {
    // Gradle Plugins
    // Bumped from 8.8.1 to 9.1.1: compileSdk 37 (required by com.wgtunnel:backend-android,
    // com.wgtunnel:backend-android-jni, com.wgtunnel:hevtunnel, and the androidx.core 1.19.0
    // they pull in transitively) needs AGP 9.1.1 or newer - see
    // https://developer.android.com/build/releases/about-agp's API-level/AGP minimum table.
    implementation("com.android.tools.build:gradle:9.1.1")
    // No explicit kotlin-gradle-plugin dependency here anymore: AGP 9.0+ enables "built-in
    // Kotlin" by default and brings its own Kotlin Gradle Plugin (KGP) at runtime (2.2.10 for
    // AGP 9.0-9.5 - see https://developer.android.com/build/migrate-to-built-in-kotlin).
    // Declaring one explicitly here would just be redundant with, and risk drifting out of sync
    // with, what AGP 9.1.1 already provides; app/build.gradle.kts's own
    // org.jetbrains.kotlin.plugin.serialization plugin (needed for com.wgtunnel:parser) already
    // pins the actual Kotlin compiler version build-wide (2.2.10, matching AGP 9.1.1's own
    // built-in version) via Gradle's automatic KGP alignment, without a separate declaration here.
}
