import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.impl.VariantOutputImpl
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.kotlin.dsl.getByName
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.HasConfigurableKotlinCompilerOptions
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinBaseExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmCompilerOptions
import java.util.Base64
import java.util.Properties
import kotlin.system.exitProcess

private val Project.android get() = extensions.getByName<ApplicationExtension>("android")

private lateinit var metadata: Properties
private lateinit var localProperties: Properties

fun Project.requireMetadata(): Properties {
    if (!::metadata.isInitialized) {
        metadata = Properties().apply {
            load(rootProject.file("nb4a.properties").inputStream())
        }
    }
    return metadata
}

fun Project.requireLocalProperties(): Properties {
    if (!::localProperties.isInitialized) {
        localProperties = Properties()

        val base64 = System.getenv("LOCAL_PROPERTIES")
        if (!base64.isNullOrBlank()) {

            localProperties.load(Base64.getDecoder().decode(base64).inputStream())
        } else if (project.rootProject.file("local.properties").exists()) {
            localProperties.load(rootProject.file("local.properties").inputStream())
        }
    }
    return localProperties
}

fun Project.setupCommon() {
    android.apply {
        // Bumped from "35.0.1"/35 to "37.0.0"/37: com.wgtunnel:backend-android,
        // com.wgtunnel:backend-android-jni, and com.wgtunnel:hevtunnel (the standalone
        // WireGuard engine's own libraries) declare a minCompileSdk of 37 themselves, and AGP
        // fails the build otherwise ("Dependency ... requires libraries and applications that
        // depend on it to compile against ... compileSdk of at least 37").
        buildToolsVersion = "37.0.0"
        compileSdk = 37
        defaultConfig {
            // Raised from 21 to 26: the WG Tunnel core libraries
            // (com.wgtunnel:backend / backend-android-jni / hevtunnel) that
            // the standalone WireGuard engine uses require minSdk 26 (Android
            // 8.0) - see https://github.com/wgtunnel/core's
            // gradle/libs.versions.toml (android-minSdk = "26"). Devices on
            // Android 5/6/7 can no longer install or update this app as a
            // result; this was a deliberate, acknowledged tradeoff to bring in
            // that engine rather than re-implementing it.
            minSdk = 26
            // Bumped from 35 to 37 alongside compileSdk above, rather than left behind it:
            // Android Studio/AGP both warn against (and this project's own long-standing
            // targetSdk == compileSdk pairing above implies) a targetSdk that trails compileSdk,
            // and there's no WireGuard-engine-specific reason to hold targetSdk back here.
            targetSdk = 37
        }
        buildTypes {
            getByName("release") {
                isMinifyEnabled = true
            }
        }
        compileOptions {
            sourceCompatibility = JavaVersion.VERSION_1_8
            targetCompatibility = JavaVersion.VERSION_1_8
        }

        lint {
            showAll = true
            checkAllWarnings = true
            checkReleaseBuilds = true
            warningsAsErrors = true
            textOutput = project.file("build/lint.txt")
            htmlOutput = project.file("build/lint.html")
        }
        packaging {
            resources.excludes.addAll(
                listOf(
                    "**/*.kotlin_*",
                    "/META-INF/*.version",
                    "/META-INF/native/**",
                    "/META-INF/native-image/**",
                    "/META-INF/INDEX.LIST",
                    "DebugProbesKt.bin",
                    "com/**",
                    "org/**",
                    "**/*.java",
                    "**/*.proto",
                    "okhttp3/**"
                )
            )
        }
        // Previously `(this as? AbstractAppExtension)?.apply { buildTypes { ... };
        // applicationVariants.forEach { ... } }`: AbstractAppExtension is the pre-AGP-9 BaseVariant
        // API's extension type, which `this` (AGP 9's ApplicationExtensionImpl$AgpDecorated) is
        // no longer an instance of - so that `as?` would now silently evaluate to null and skip
        // this whole block (buildTypes included) every time, not just the applicationVariants
        // part of it, rather than throwing. buildTypes itself needs no such cast (it's on the
        // modern ApplicationExtension interface too); only the output-renaming loop below it
        // actually relied on the legacy BaseVariant API, so that part alone is migrated to
        // androidComponents.onVariants - see the "Renaming an APK" recipe at
        // https://developer.android.com/build/releases/gradle-plugin-roadmap and
        // https://developer.android.com/agents/skills/build/agp/agp-9-upgrade/references/recipes.
        buildTypes {
            getByName("release") {
                isShrinkResources = true
                if (System.getenv("nkmr_minify") == "0") {
                    isShrinkResources = false
                    isMinifyEnabled = false
                }
            }
            getByName("debug") {
                applicationIdSuffix = "debug"
                // `debuggable(true)`/`jniDebuggable(true)` (method-call syntax) are from
                // com.android.build.gradle.internal.dsl.BuildType, the legacy Groovy-era DSL
                // implementation - the ApplicationBuildType interface this `getByName` block now
                // resolves to (since the AbstractAppExtension cast was removed above) only
                // exposes these as plain `var` properties.
                isDebuggable = true
                isJniDebuggable = true
            }
        }
    }
    extensions.getByType<ApplicationAndroidComponentsExtension>().onVariants { variant ->
        variant.outputs.forEach { output ->
            if (output is VariantOutputImpl) {
                output.outputFileName.set(
                    output.outputFileName.get().replace(
                        "app", "${project.name}-" + output.versionName.orNull
                    ).replace("-release", "").replace("-oss", "")
                )
            }
        }
    }
    // Migrated from the old `(android as ExtensionAware).extensions
    // .getByName<KotlinJvmOptions>("kotlinOptions") { jvmTarget = ... }` DSL (which lived inside
    // the android.apply{} block above): that API belonged to the org.jetbrains.kotlin.android
    // plugin, which was just removed from app/build.gradle.kts (AGP 9.0+'s built-in Kotlin
    // support replaces it and registers its own `kotlin` project extension instead - hence this
    // sits at the Project level, as a sibling to android.apply{} above, rather than nested
    // inside it). AGP 9's own migration guide ("Migrate the android.kotlinOptions{} DSL" step at
    // https://developer.android.com/build/migrate-to-built-in-kotlin) shows this as a bare
    // `kotlin { compilerOptions { ... } }` block, but that short form is only available inside
    // an actual .gradle.kts script (org.gradle.kotlin.dsl.* and this extension's DSL accessor
    // are both implicitly imported there) - this file is a plain .kt file in buildSrc, where
    // neither is, so the extension has to be looked up explicitly instead, the same way
    // `private val Project.android` above already does for the android {} extension.
    extensions.getByType<KotlinBaseExtension>().let { kotlinExtension ->
        if (kotlinExtension is HasConfigurableKotlinCompilerOptions<*>) {
            val options = kotlinExtension.compilerOptions
            if (options is KotlinJvmCompilerOptions) {
                options.jvmTarget.set(JvmTarget.JVM_1_8)
            }
        }
    }
}

fun Project.setupAppCommon() {
    setupCommon()

    val lp = requireLocalProperties()
    val keystorePwd = lp.getProperty("KEYSTORE_PASS") ?: System.getenv("KEYSTORE_PASS")
    val alias = lp.getProperty("ALIAS_NAME") ?: System.getenv("ALIAS_NAME")
    val pwd = lp.getProperty("ALIAS_PASS") ?: System.getenv("ALIAS_PASS")

    android.apply {
        if (keystorePwd != null) {
            signingConfigs {
                create("release") {
                    storeFile = rootProject.file("release.keystore")
                    storePassword = keystorePwd
                    keyAlias = alias
                    keyPassword = pwd
                }
            }
        }
        buildTypes {
            val key = signingConfigs.findByName("release")
            if (key != null) {
                getByName("release").signingConfig = key
                getByName("debug").signingConfig = key
            }
        }
    }
}

fun Project.setupApp() {
    val pkgName = requireMetadata().getProperty("PACKAGE_NAME")
    val verName = requireMetadata().getProperty("VERSION_NAME")
    val verCode = (requireMetadata().getProperty("VERSION_CODE").toInt()) * 5
    android.apply {
        defaultConfig {
            applicationId = pkgName
            versionCode = verCode
            versionName = verName
            buildConfigField("String", "PRE_VERSION_NAME", "\"\"")
        }
    }
    setupAppCommon()

    android.apply {
        // No `this as AbstractAppExtension` cast anymore: buildTypes/splits/flavorDimensions/
        // productFlavors below are all on the modern ApplicationExtension interface already (the
        // cast was only ever needed for applicationVariants further down, which is migrated to
        // androidComponents.onVariants below instead - same reasoning as setupCommon()'s own
        // AbstractAppExtension cast removal above).

        buildTypes {
            getByName("release") {
                proguardFiles(
                    getDefaultProguardFile("proguard-android-optimize.txt"),
                    file("proguard-rules.pro")
                )
            }
        }

        splits.abi {
            reset()
            isEnable = true
            isUniversalApk = true
            include("armeabi-v7a")
            include("arm64-v8a")
            include("x86")
            include("x86_64")
        }

        flavorDimensions += "vendor"
        productFlavors {
            create("oss")
            create("fdroid")
            create("play")
            create("preview") {
                buildConfigField(
                    "String",
                    "PRE_VERSION_NAME",
                    "\"${requireMetadata().getProperty("PRE_VERSION_NAME")}\""
                )
            }
        }

        for (abi in listOf("Arm64", "Arm", "X64", "X86")) {
            tasks.create("assemble" + abi + "FdroidRelease") {
                dependsOn("assembleFdroidRelease")
            }
        }

        sourceSets.getByName("main").apply {
            jniLibs.srcDir("executableSo")
        }
    }
    // Previously `(android as AbstractAppExtension).applicationVariants.all { outputs.all { ... } }`
    // just above - migrated the same way, and for the same reason, as setupCommon()'s own
    // applicationVariants rename above (that one tagged with project.name/versionName; this one
    // with the fixed "DeltaBox" name and its own -preview handling).
    extensions.getByType<ApplicationAndroidComponentsExtension>().onVariants { variant ->
        variant.outputs.forEach { output ->
            if (output is VariantOutputImpl) {
                val outputFileName = output.outputFileName.get()
                val isPreview = outputFileName.contains("-preview")
                output.outputFileName.set(
                    if (isPreview) {
                        outputFileName.replace(project.name, "DeltaBox").replace("-preview", "")
                    } else {
                        outputFileName.replace(project.name, "DeltaBox")
                            .replace("-release", "")
                            .replace("-oss", "")
                    }
                )
            }
        }
    }
}
