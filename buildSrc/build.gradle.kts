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
    // THE REAL FIX for the Kotlin metadata mismatch that the root build.gradle.kts's own
    // buildscript{} override (same classpath line, same version) could never reach:
    // buildSrc is built and loaded *before* the root project, and its resolved classpath
    // becomes the *parent* classloader for every build script in the main build, including
    // root build.gradle.kts itself (see
    // https://github.com/customerio/customerio-android/pull/947, which hit this exact
    // problem: "buildSrc's classpath is the parent of every build script's classpath, so
    // that AGP always loaded... the compatibility job's override never took effect").
    // Concretely: this module's `com.android.tools.build:gradle:9.1.1` pulls in AGP's
    // built-in-Kotlin runtime dependency on KGP 2.2.10 with nothing here to bump it, so that
    // 2.2.10 compiler gets loaded into the parent classloader first; the root project's
    // later, separate buildscript{} classpath override to 2.4.10 is a *child*-scope
    // classpath addition that can add the newer KGP's classes alongside the old ones, but
    // can't retroactively replace the compiler instance the parent classloader already
    // committed to by the time built-in Kotlin's KotlinCompile task runs - hence the
    // previous comment here being wrong: buildSrc's classpath is emphatically not
    // "independent" of which KGP version wins for the whole build, only of whether buildSrc
    // itself compiles successfully (which is a separate, weaker guarantee). The actual fix
    // is to request the same KGP version here too, so the parent classloader never loads
    // 2.2.10 in the first place.
    implementation("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.10")
}
