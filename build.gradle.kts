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
    // are @Serializable), pulled in as part of the standalone WireGuard engine. Bumped
    // from 2.2.10 (AGP 9.0-9.5's own built-in-Kotlin default) to 2.4.10: com.wgtunnel's
    // published artifacts (parser/backend/backend-android-jni/hevtunnel 1.2.0, and the
    // kotlin-stdlib they in turn depend on) all carry Kotlin 2.4.0 metadata, which a
    // 2.2.x compiler can't read ("the actual metadata version is 2.4.0, but the
    // compiler version 2.2.0 can read versions up to 2.3.0"). Per AGP's own migration
    // guide, overriding built-in Kotlin's bundled KGP version upward like this is
    // supported ("any version 2.2.10 or higher works with built-in Kotlin enabled" -
    // https://developer.android.com/build/migrate-to-built-in-kotlin); declaring this
    // plugin's version here is what makes Gradle's automatic KGP alignment resolve the
    // whole build's Kotlin compiler to 2.4.10, overriding AGP 9.1.1's own 2.2.10
    // default, without buildSrc needing its own separate kotlin-gradle-plugin
    // classpath entry.
    id("org.jetbrains.kotlin.plugin.serialization") version "2.4.10" apply false
}
