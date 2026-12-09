// Top-level build file where you can add configuration options common to all sub-projects/modules.
allprojects {
    apply(from = "${rootProject.projectDir}/repositories.gradle.kts")
}

tasks.register<Delete>("clean") {
    delete(rootProject.buildDir)
}

plugins {
    // Bumped again, from 2.3.6 to 2.3.14 (latest stable on Maven Central as of this
    // writing): needed to track the Kotlin compiler bump to 2.4.10 just below - KSP
    // 2.3.x's own compatibility table requires "Kotlin Gradle Plugin (KGP) 2.2.10 or
    // higher" (https://github.com/google/ksp), and since KSP 2.3.0 its version
    // numbering is independent of the exact Kotlin version (unlike the old
    // 2.0.21-1.0.27-style tags), so there's no single KSP version "matched" to 2.4.10
    // specifically - 2.3.14 is simply the newest available, carrying the most bug fixes.
    id("com.google.devtools.ksp") version "2.3.14" apply false
    // Required by com.wgtunnel:parser (its Config/PeerSection/InterfaceSection models
    // are @Serializable), pulled in as part of the standalone WireGuard engine.
    // NOTE: this plugin's own version does NOT control the built-in-Kotlin compiler
    // version (that was tried here previously and didn't work - the build still ran
    // Kotlin 2.2.0, because org.jetbrains.kotlin.plugin.serialization is just a
    // compiler plugin and isn't part of Gradle's KGP-alignment mechanism). Kept at a
    // version compatible with the 2.4.10 compiler forced below.
    id("org.jetbrains.kotlin.plugin.serialization") version "2.4.10" apply false
    // THE ACTUAL FIX for the Kotlin metadata mismatch ("the actual metadata version is
    // 2.4.0, but the compiler version 2.2.0 can read versions up to 2.3.0"): AGP 9.1.1's
    // built-in Kotlin bundles KGP 2.2.10 by default, and that version is fixed to the
    // AGP version - it is not influenced by any other plugin's declared version.
    // com.wgtunnel's published artifacts (parser/backend/backend-android-jni/hevtunnel
    // 1.2.0, and the kotlin-stdlib they depend on) carry Kotlin 2.4.0 metadata, which a
    // 2.2.x compiler can't read.
    // Per Google's current built-in-Kotlin version-bump instructions
    // (https://developer.android.com/build/releases/about-agp, "Update the Android
    // Gradle plugin" section), the supported way to raise the built-in Kotlin compiler
    // version is to declare org.jetbrains.kotlin.android here at root, apply false, with
    // the desired version - NOT to apply it in any module (that still throws "Cannot add
    // extension with name 'kotlin'..." under built-in Kotlin, which is why it's correctly
    // absent from app/build.gradle.kts). Declaring it only here, unapplied, just pins the
    // version Gradle's automatic KGP alignment resolves to build-wide.
    id("org.jetbrains.kotlin.android") version "2.4.10" apply false
}
