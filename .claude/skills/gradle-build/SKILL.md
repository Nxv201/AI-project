---
name: gradle-build
description: Android Gradle setup covering Kotlin DSL, version catalogs, convention plugins, build types and flavors, KSP, build speed, and fixing dependency conflicts. Use when touching any build file or a build fails.
---

# Gradle for Android

## Layout
- `settings.gradle.kts`: repositories and `include(":app", ":core:data", ...)`.
- `gradle/libs.versions.toml`: every version, library and plugin. Build files reference `libs.*` and `alias(libs.plugins.*)`; never hard-code versions in module files.
- `build-logic/convention/`: convention plugins (`AndroidApplicationConventionPlugin`, `AndroidLibraryComposeConventionPlugin`, `HiltConventionPlugin`) so modules stay a few lines long.

## Versions
Versions of AGP, Kotlin, Compose BOM, KSP and libraries change often. Before adding or upgrading, look up the current stable release and its compatibility (KSP version must match Kotlin; AGP has a minimum Gradle version). Use the Compose BOM instead of individual Compose versions. Upgrade one thing at a time.

## Build types and signing
```kotlin
android {
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release") // values from env or keystore.properties
        }
    }
}
```
Secrets (API keys, signing passwords) come from `local.properties`, environment variables or CI secrets, never from committed files.

## Speed
`org.gradle.caching=true`, `org.gradle.configuration-cache=true`, `org.gradle.parallel=true` in `gradle.properties`; KSP instead of kapt; avoid `buildConfig = true` and unnecessary features per module.

## Diagnosing
- Dependency conflicts: `./gradlew :app:dependencies --configuration releaseRuntimeClasspath` or `dependencyInsight --dependency <name>`.
- Slow builds: `./gradlew assembleDebug --scan` or `--profile`.
- R8 issues: read `app/build/outputs/mapping/release/`, add narrow `-keep` rules, retest the release build.
