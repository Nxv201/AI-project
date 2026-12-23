plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
}

// Release signing comes from environment variables so the keystore and its passwords never live in the repo.
// CI sets them from GitHub Secrets (see docs/APK-SIGNING-GUIDE.md). When none are set (pull requests, local
// builds) assembleRelease still works and produces an unsigned app-release-unsigned.apk.
val releaseSigningEnv =
    listOf(
        "FUNDMATE_KEYSTORE_PATH",
        "FUNDMATE_KEYSTORE_PASSWORD",
        "FUNDMATE_KEY_ALIAS",
        "FUNDMATE_KEY_PASSWORD"
    ).associateWith { providers.environmentVariable(it).orNull?.takeIf(String::isNotBlank) }
val hasReleaseSigning = releaseSigningEnv.values.all { it != null }
if (!hasReleaseSigning && releaseSigningEnv.values.any { it != null }) {
    val missing = releaseSigningEnv.filterValues { it == null }.keys
    throw GradleException("Release signing is partly configured; missing: ${missing.joinToString()}")
}

android {
    namespace = "com.nxv.fundmate"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.nxv.fundmate"
        minSdk = 26
        targetSdk = 37
        versionCode = 18
        versionName = "1.7.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseSigningEnv.getValue("FUNDMATE_KEYSTORE_PATH")!!)
                storePassword = releaseSigningEnv.getValue("FUNDMATE_KEYSTORE_PASSWORD")
                keyAlias = releaseSigningEnv.getValue("FUNDMATE_KEY_ALIAS")
                keyPassword = releaseSigningEnv.getValue("FUNDMATE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // null (unsigned) unless all four FUNDMATE_* signing variables are set.
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Phones only. Leaves out the camera and QR code for the x86 emulators that debug builds run on.
            //noinspection ChromeOsAbiSupport
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
    sourceSets {
        // Exported Room schemas, read by MigrationTestHelper in JVM (Robolectric) tests. Robolectric only
        // sees the app variant's assets (not the test source set's), so they ship in debug builds only.
        getByName("debug").assets.directories.add("$projectDir/schemas")
    }
    lint {
        warningsAsErrors = true
        abortOnError = true
        // Version-bump checks fail the build every time a library releases; we update on purpose instead.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)

    // Reads QR codes in pictures. Pure Java, so its code also runs in JVM tests.
    implementation(libs.zxing.core)
    // Scans QR codes: CameraX shows the camera, zxing-cpp reads its frames on the phone.
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.compose)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.zxing.cpp)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.room.testing)
}
