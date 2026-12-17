---
description: Prepare an Android release build and stage it on a Google Play testing track
argument-hint: <version, e.g. 1.4.0> [track: internal|closed|open|production]
---

Prepare release: $ARGUMENTS

Use the `release-engineer` agent and the `play-release` skill.

1. **Pre-flight**: working tree clean, on the release branch, `./gradlew testDebugUnitTest lint` green, CHANGELOG updated.
2. **Version**: bump `versionCode` and `versionName`. Commit.
3. **Build**: `./gradlew :app:bundleRelease`. Confirm minify and shrink are on, keep the mapping file, note the AAB path and size.
4. **Smoke test**: install a release-signed build (for example via `bundletool build-apks --connected-device`) and check the main flows.
5. **Release notes**: draft user-facing notes per locale. Show them to the user.
6. **Upload**: STOP and ask the user before any upload. Default track is internal. Production uploads must use a staged rollout and need explicit approval.
7. **Tag**: after upload, tag `v<version>` and record the rollout plan.
