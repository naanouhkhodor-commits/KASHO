import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// ---- Versioning -------------------------------------------------------------
// versionName comes from -Pkasho.versionName (CI passes the git tag) or gradle.properties.
// versionCode = MAJOR*10000 + MINOR*100 + PATCH  -> strictly increasing with semver.
val kashoVersionName: String = (project.findProperty("kasho.versionName") as String?)
    ?.removePrefix("v") ?: "1.0.0"
val kashoVersionCode: Int = run {
    val parts = kashoVersionName.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
    val (major, minor, patch) = (parts + listOf(0, 0, 0)).take(3)
    require(minor < 100 && patch < 100) { "minor/patch must be < 100 for versionCode scheme" }
    major * 10000 + minor * 100 + patch
}

// ---- Release signing ----------------------------------------------------------
// Read from environment (CI secrets) or from an untracked keystore.properties file.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
// Values are trimmed: secrets pasted into GitHub often carry a trailing newline.
fun signingValue(env: String, prop: String): String? =
    (System.getenv(env)?.takeIf { it.isNotBlank() } ?: keystoreProps.getProperty(prop))?.trim()

val releaseStoreFile = signingValue("KASHO_KEYSTORE_PATH", "storeFile")
val hasReleaseSigning = releaseStoreFile != null && file(releaseStoreFile).exists()

// Repository used by the in-app updater (GitHub Releases).
val updateRepo: String = (project.findProperty("kasho.updateRepo") as String?)
    ?: System.getenv("GITHUB_REPOSITORY")?.takeIf { it.isNotBlank() }
    ?: "naanouhkhodor-commits/KASHO"

android {
    namespace = "com.kasho.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.kasho.app"
        minSdk = 26
        targetSdk = 35
        versionCode = kashoVersionCode
        versionName = kashoVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "UPDATE_REPO", "\"$updateRepo\"")
        vectorDrawables { useSupportLibrary = true }
        // Only ship the languages KASHO is translated into.
        resourceConfigurations += setOf("en", "ar", "fr", "es", "de", "tr", "fa", "ur", "ru", "pt", "in", "hi", "zh-rCN")
    }

    // Two distributions of the same app (same applicationId, same signing key):
    //  - direct: GitHub Releases APK with the built-in updater.
    //  - play:   Google Play build. Play forbids self-updating, so the updater, the
    //            REQUEST_INSTALL_PACKAGES permission and network access are all removed.
    flavorDimensions += "store"
    productFlavors {
        create("direct") {
            dimension = "store"
            isDefault = true
            buildConfigField("boolean", "SELF_UPDATE", "true")
        }
        create("play") {
            dimension = "store"
            buildConfigField("boolean", "SELF_UPDATE", "false")
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseStoreFile!!)
                storePassword = signingValue("KASHO_KEYSTORE_PASSWORD", "storePassword")
                keyAlias = signingValue("KASHO_KEY_ALIAS", "keyAlias")
                keyPassword = signingValue("KASHO_KEY_PASSWORD", "keyPassword")
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseSigning) signingConfig = signingConfigs.getByName("release")
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    sourceSets {
        // Exported Room schemas are used by migration tests.
        getByName("debug").assets.srcDir("$projectDir/schemas")
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
            all { test ->
                System.getenv("ROBOLECTRIC_REPO")?.let { test.systemProperty("robolectric.dependency.repo.url", it) }
                test.maxHeapSize = "3g"
                // Screenshots are only written when explicitly requested (UI review).
                if (System.getenv("KASHO_SCREENSHOTS") != null) test.systemProperty("roborazzi.test.record", "true")
                test.systemProperty("roborazzi.output.dir", "${rootProject.projectDir}/docs/screenshots")
            }
        }
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/LICENSE*")
    }

    androidResources {
        @Suppress("UnstableApiUsage")
        generateLocaleConfig = true
    }

    applicationVariants.all {
        val store = flavorName
        outputs.all {
            (this as com.android.build.gradle.internal.api.BaseVariantOutputImpl).outputFileName =
                if (store == "play") "KASHO-${defaultConfig.versionName}-play-${buildType.name}.apk"
                else "KASHO-${defaultConfig.versionName}-${buildType.name}.apk"
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.splashscreen)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.compose.animation)
    implementation(libs.haze)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.junit)
    testImplementation(libs.androidx.room.testing)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
}
