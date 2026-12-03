// Top-level build file where you can add configuration options common to all sub-projects/modules.
allprojects {
    apply(from = "${rootProject.projectDir}/repositories.gradle.kts")
}

tasks.register<Delete>("clean") {
    delete(rootProject.buildDir)
}

plugins {
    // Bumped from 2.0.21-1.0.27 to 2.3.6: KSP versions below 2.3.1 have a known
    // circular-dependency bug between KSP and KAPT under AGP 9.0+ (fixed in KSP
    // 2.3.5 - see google/ksp#2743), and since KSP 2.3.0 its version numbering is
    // no longer tied 1:1 to a specific Kotlin compiler version (unlike the old
    // 2.0.21-1.0.27-style tags), so this no longer needs to match the Kotlin
    // version below - see
    // https://github.com/kotlin/kotlin-agent-skills/blob/main/skills/kotlin-tooling-agp9-migration/references/VERSION-MATRIX.md's
    // AGP 9 compatibility table (KSP minimum 2.3.1, recommended 2.3.6).
    id("com.google.devtools.ksp") version "2.3.6" apply false
    // Required by com.wgtunnel:parser (its Config/PeerSection/InterfaceSection
    // models are @Serializable), pulled in as part of the standalone WireGuard
    // engine. Version bumped from 2.0.21 to 2.2.10 alongside the AGP 9.1.1 bump
    // above: AGP 9.0-9.5's built-in Kotlin support has a runtime dependency on
    // KGP 2.2.10 (see https://developer.android.com/build/migrate-to-built-in-kotlin),
    // and declaring this plugin's version at 2.2.10 here is what makes Gradle's
    // automatic KGP alignment resolve the whole build's Kotlin compiler to that
    // same version, matching AGP's own expectation, without buildSrc needing its
    // own separate kotlin-gradle-plugin classpath entry anymore.
    id("org.jetbrains.kotlin.plugin.serialization") version "2.2.10" apply false
}
