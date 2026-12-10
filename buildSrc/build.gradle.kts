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
    // No explicit kotlin-gradle-plugin dependency here: buildSrc is its own separate Gradle
    // build, with its own classpath, independent of the root project's build.gradle.kts - the
    // buildscript { classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.10") } override
    // added there to fix the com.wgtunnel Kotlin-metadata mismatch (see the comment on that
    // block) has no effect here and isn't needed here either: buildSrc has no dependency on
    // com.wgtunnel's artifacts, only on AGP itself, so its own `kotlin-dsl`-provided compiler
    // (2.2.10, AGP 9.1.1's built-in-Kotlin default) compiles it without any metadata-version
    // conflict, as the build logs confirm (":buildSrc:compileKotlin" succeeds with only
    // unrelated deprecation warnings).
}
