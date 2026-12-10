// buildscript{} MUST be the very first statement in this file - Gradle only special-cases
// buildscript{} extraction (to configure the script's own classpath before anything else
// is compiled/evaluated) when it is literally the first block. Previously this block sat
// below allprojects{} and the clean task, so Gradle treated it as an ordinary, oddly-placed
// statement instead of the classpath-configuring block it's meant to be - the kotlin-stdlib
// dependency version still got bumped to 2.4.10 (visible in build logs as
// "jetified-kotlin-stdlib-2.4.10.jar"), but the actual Kotlin compiler used by built-in
// Kotlin's KotlinCompile task stayed at the old 2.2.0, because that part of the override
// never took effect in time. Moving this block to the top (before even allprojects{} and
// the clean task) is the fix for that.
//
// THE FIX for the Kotlin metadata mismatch ("the actual metadata version is 2.4.0, but
// the compiler version 2.2.0 can read versions up to 2.3.0"): AGP 9.1.1's built-in Kotlin
// bundles KGP 2.2.10 by default. com.wgtunnel's published artifacts
// (parser/backend/backend-android-jni/hevtunnel 1.2.0, and the kotlin-stdlib they depend
// on) carry Kotlin 2.4.0 metadata, which a 2.2.x compiler can't read.
//
// Earlier attempts at this didn't work and are recorded here so they aren't retried:
//  1. Setting org.jetbrains.kotlin.plugin.serialization's version to 2.4.10 in the
//     plugins{} block below - that plugin is just a compiler plugin and has no effect on
//     which KGP version built-in Kotlin uses.
//  2. Declaring id("org.jetbrains.kotlin.android") version "2.4.10" apply false in the
//     plugins{} block - this failed with "Error resolving plugin
//     org.jetbrains.kotlin.android]: The request for this plugin could not be satisfied
//     because the plugin is already on the classpath with an unknown version, so
//     compatibility cannot be checked." Built-in Kotlin already puts
//     org.jetbrains.kotlin.android on the classpath itself (unversioned), so asking the
//     plugins{} DSL to additionally resolve a specific version of the same plugin ID
//     conflicts with that existing, version-less entry.
//  3. Adding the buildscript{} classpath override below, but placed after allprojects{}
//     and the clean task instead of as the file's first statement - this is the ordering
//     bug described above: it changed the dependency graph but not the compiler worker.
//  4. Having this override only here, at the root, without the identical override also in
//     buildSrc/build.gradle.kts. buildSrc is built and loaded *before* this root project,
//     and its resolved classpath becomes the *parent* classloader for every script in the
//     main build, this file included - so buildSrc's own `com.android.tools.build:gradle`
//     dependency (with no KGP override of its own) loaded AGP's bundled KGP 2.2.10 into
//     that parent classloader first, and this file's buildscript{} override, evaluated
//     afterward in a child scope, could never retroactively replace it. See
//     buildSrc/build.gradle.kts for the actual fix (the same classpath line added there
//     too) and https://github.com/customerio/customerio-android/pull/947, which hit and
//     documented this exact buildSrc-classpath-precedence problem.
//
// The actually-documented mechanism (Google's AGP 9.0.0 release notes, "Upgrade to a
// higher KGP version": https://developer.android.com/build/releases/agp-9-0-0-release-notes)
// is a buildscript classpath dependency on kotlin-gradle-plugin itself, which built-in
// Kotlin then aligns to instead of its own bundled 2.2.10 - this works *with* built-in
// Kotlin staying enabled, no plugins{} entry and no android.builtInKotlin=false needed.
// This override must be declared in every Gradle build that loads before or alongside the
// main build - here, that means both this file and buildSrc/build.gradle.kts.
//
// buildscript{} has its own repositories scope, separate from the project-level
// repositories.gradle.kts applied via allprojects{} below (that one only configures
// project dependency repos, not the buildscript classpath) - so it needs its own
// repositories{} block, not an apply(from=...) of that file.
buildscript {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    dependencies {
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.10")
    }
}

plugins {
    // Bumped again, from 2.3.6 to 2.3.14 (latest stable on Maven Central as of this
    // writing): needed to track the Kotlin compiler bump to 2.4.10 above - KSP 2.3.x's
    // own compatibility table requires "Kotlin Gradle Plugin (KGP) 2.2.10 or higher"
    // (https://github.com/google/ksp).
    id("com.google.devtools.ksp") version "2.3.14" apply false
    // Required by com.wgtunnel:parser (its Config/PeerSection/InterfaceSection models
    // are @Serializable), pulled in as part of the standalone WireGuard engine. This
    // plugin ID is resolved independently through the normal plugins{} DSL (the
    // buildscript classpath above only affects which KGP built-in Kotlin aligns to), so
    // it still needs its own explicit, compatible version here.
    id("org.jetbrains.kotlin.plugin.serialization") version "2.4.10" apply false
}

// Top-level build file where you can add configuration options common to all sub-projects/modules.
allprojects {
    apply(from = "${rootProject.projectDir}/repositories.gradle.kts")
}

tasks.register<Delete>("clean") {
    delete(rootProject.buildDir)
}
