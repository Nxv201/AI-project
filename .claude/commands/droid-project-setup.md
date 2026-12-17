---
description: Set up or audit an Android project's foundation (modules, version catalog, DI, quality tools, CI)
argument-hint: [new|audit] [app name or path]
---

Set up or audit the Android project foundation: $ARGUMENTS

If the repository has no Android project yet, create one; otherwise audit the existing one and propose fixes.

Target baseline (adapt to what exists, explain deviations):
- Kotlin, Jetpack Compose + Material 3, single Activity, Navigation Compose with type-safe routes.
- `gradle/libs.versions.toml` for every dependency; convention plugins in `build-logic/` once there are more than two modules.
- Hilt with KSP; Room with exported schemas; DataStore; coroutines + Flow.
- Quality: Android Lint with `warningsAsErrors` for new code, detekt, ktlint or Spotless formatting; a lint baseline only for legacy code.
- Tests: `MainDispatcherRule`, Turbine, a fake for each repository, one Compose UI test as an example.
- CI: GitHub Actions running `./gradlew build testDebugUnitTest lint detekt` on pull requests, with Gradle caching.
- `.gitignore` covers `local.properties`, `*.jks`, `keystore.properties`, `build/`.

Steps:
1. Use the `android-architect` agent to inspect the project (or decide the initial structure) and write `docs/architecture.md`.
2. Look up current stable versions of AGP, Kotlin, KSP and the Compose BOM before writing the version catalog. Make sure KSP matches Kotlin.
3. Apply the baseline in small commits, building after each (`./gradlew assembleDebug`).
4. Report what was set up, what was skipped, and the commands to build, test and lint.
