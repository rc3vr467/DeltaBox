@file:Suppress("UnstableApiUsage")

plugins {
    id("com.android.application")
    // `id("kotlin-android")` removed: AGP 9.0+ has built-in Kotlin support enabled by default,
    // and applying org.jetbrains.kotlin.android (aka "kotlin-android") alongside it throws
    // "Cannot add extension with name 'kotlin', as there is an extension already registered
    // with that name" - AGP 9 registers that extension itself now. See
    // https://developer.android.com/build/migrate-to-built-in-kotlin's "Remove the kotlin-android
    // plugin" migration step. Built-in Kotlin only replaces kotlin-android specifically, per
    // that same migration guide - kotlin-parcelize (see the comment just below) is removed for
    // an unrelated reason of its own, not because built-in Kotlin requires it.
    id("com.google.devtools.ksp")
    // `id("kotlin-parcelize")` removed: every @Parcelize class in this codebase (RuleEntity,
    // TrafficData, SpeedDisplayData, and the ProfileIdArg/GroupIdArg nested classes in
    // ProfileSettingsActivity/RouteSettingsActivity/GroupSettingsActivity) was converted to a
    // hand-written Parcelable implementation instead, working around kotlin-parcelize's own
    // known incompatibility with AGP 9's built-in Kotlin (code generation silently fails, or
    // conflicts with KSP - see google/ksp#3053 and IndiaOlx/media-picker-android#35). The plugin
    // is no longer applied anywhere in this module, so it's removed here rather than left
    // declared-but-unused.
    id("org.jetbrains.kotlin.plugin.serialization")
}

setupApp()

android {
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
    }
    ksp {
        arg("room.incremental", "true")
        arg("room.schemaLocation", "$projectDir/schemas")
    }
    bundle {
        language {
            enableSplit = false
        }
    }
    buildFeatures {
        buildConfig = true
        viewBinding = true
        aidl = true
    }
    namespace = "io.nekohasekai.sagernet"
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }
    androidResources {
        generateLocaleConfig = true
    }
}

dependencies {

    implementation(fileTree("libs"))

    // Standalone WireGuard/AmneziaWG engine (WG Tunnel's core) - now this app's ONLY WireGuard
    // engine (sing-box's own wireguard endpoint is fully disabled, see libcore/build.sh's build
    // tags and ProxyEntity.kt/GroupUpdater.kt's WireGuard-in-chain handling). All four artifacts
    // are published together under one version number - see https://github.com/wgtunnel/core.
    // backend-android-jni/hevtunnel bundle their own prebuilt native libraries (no local
    // NDK/CMake build needed here, unlike libcore's own sing-box native build).
    //
    // Bumped from 1.2.0 to 1.14.1 (the version the official wgtunnel/android app itself
    // currently depends on, confirmed from its own gradle/libs.versions.toml's `core = "1.14.1"`
    // line - wgtunnel/android 5.12.0's own release notes confirm this exact bump, "deps: bump
    // core to 1.14.1") to pick up multihop support. NOTE: an earlier version of this comment
    // said 1.4.1 - that was a misreading of "1.14.1" as "1.4.1" (easy to do at a glance) and was
    // wrong: 1.4.1 is a real, much older released version of this library whose Tunnel interface
    // (verified directly, not inferred) has none of strictSplitTunnel/entryIpStrategy/
    // entryDynamicDnsRecovery at all, which is exactly why the build failed with "'X' overrides
    // nothing" for all three. This is a real API change in com.wgtunnel.backend.Tunnel, not just
    // a version bump - see the updated DeltaBoxWireGuardTunnelInstance.kt (now overrides
    // strictSplitTunnel for real, because the interface genuinely has it as of 1.14.1 - see that
    // file's own comment on this - plus two new members, entryIpStrategy and
    // entryDynamicDnsRecovery, that didn't exist in 1.2.0 or 1.4.1 at all).
    implementation("com.wgtunnel:parser:1.14.1")
    implementation("com.wgtunnel:backend:1.14.1")
    implementation("com.wgtunnel:backend-android-jni:1.14.1")
    implementation("com.wgtunnel:hevtunnel:1.14.1")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.6.4")
    implementation("androidx.core:core-ktx:1.9.0")
    implementation("androidx.recyclerview:recyclerview:1.3.0")
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.fragment:fragment-ktx:1.5.6")
    implementation("androidx.browser:browser:1.5.0")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.navigation:navigation-fragment-ktx:2.5.3")
    implementation("androidx.navigation:navigation-ui-ktx:2.5.3")
    implementation("androidx.preference:preference-ktx:1.2.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("androidx.work:work-runtime-ktx:2.8.1")
    implementation("androidx.work:work-multiprocess:2.8.1")

    implementation("com.google.android.material:material:1.8.0")
    implementation("com.google.code.gson:gson:2.9.0")

    implementation("com.github.jenly1314:zxing-lite:2.1.1")
    implementation("com.blacksquircle.ui:editorkit:2.6.0")
    implementation("com.blacksquircle.ui:language-base:2.6.0")
    implementation("com.blacksquircle.ui:language-json:2.6.0")

    implementation("com.squareup.okhttp3:okhttp:5.0.0-alpha.3")
    implementation("org.yaml:snakeyaml:1.30")
    implementation("com.github.daniel-stoneuk:material-about-library:3.2.0-rc01")
    implementation("com.jakewharton:process-phoenix:2.1.2")
    implementation("com.esotericsoftware:kryo:5.2.1")
    implementation("com.google.guava:guava:31.0.1-android")
    implementation("org.ini4j:ini4j:0.5.4")

    implementation("com.simplecityapps:recyclerview-fastscroll:2.0.1") {
        exclude(group = "androidx.recyclerview")
        exclude(group = "androidx.appcompat")
    }

    // Bumped from 2.6.1: Room 2.6.1's KSP2 code generation for a plain `suspend fun` DAO
    // method (e.g. ProxyGroup.Dao.subscriptions()) is buggy against newer Kotlin/KSP -
    // it emits two mismatched Java overloads of the generated _Impl method (one with a
    // Continuation<? super List<ProxyGroup>> parameter matching the Dao interface, one
    // with a Continuation<List<ProxyGroup>> that doesn't), which javac then rejects as a
    // "name clash ... have the same erasure" between two methods neither of which counts
    // as overriding the Dao interface's actual abstract method. This is a known Room
    // 2.6.1 + KSP2 codegen bug, fixed since Room 2.7 (verified fix in a sibling
    // NekoBox-for-Android-based project's own 2.6.1->2.7.2 bump, PR #8 on
    // hawkff/NekoBoxForAndroid, which also confirmed Roomigrant 0.3.4 below stays
    // compatible). 2.8.5 is the current stable Room 2.x release as of this writing -
    // still the same room-runtime/room-compiler/room-ktx, @Dao/@Query/@Delete annotation
    // API as 2.6.1 (unlike the unrelated, separately-versioned Room 3.0, which is a
    // breaking Kotlin-first rewrite) - so this is a same-API bugfix bump, not a migration.
    implementation("androidx.room:room-runtime:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    implementation("com.github.MatrixDev.Roomigrant:RoomigrantLib:0.3.4")
    ksp("com.github.MatrixDev.Roomigrant:RoomigrantCompiler:0.3.4")

    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.0.3")
}
