// Top-level build file where you can add configuration options common to all sub-projects/modules.
allprojects {
    apply(from = "${rootProject.projectDir}/repositories.gradle.kts")
}

tasks.register<Delete>("clean") {
    delete(rootProject.buildDir)
}

plugins {
    id("com.google.devtools.ksp") version "2.0.21-1.0.27" apply false
    // Required by com.wgtunnel:parser (its Config/PeerSection/InterfaceSection
    // models are @Serializable), pulled in as part of the standalone WireGuard
    // engine. Version matches this project's Kotlin version (2.0.21, inferred
    // from the ksp version above, which tracks Kotlin 1:1).
    id("org.jetbrains.kotlin.plugin.serialization") version "2.0.21" apply false
}
