---
name: play-release
description: Shipping Android apps to Google Play covering versioning, App Bundles, Play App Signing, testing tracks, staged rollout, release notes and pre-launch checks. Use when preparing or publishing a release.
---

# Google Play release

## Checklist
1. `versionCode` increased, `versionName` updated, changelog written.
2. `targetSdk` meets Google Play's current requirement (check the Play Console help page; it moves every year).
3. Release build is minified and shrunk, tested on a real device, crash-free on main flows.
4. Lint and tests green; no debug flags (`android:debuggable`, verbose logging, test endpoints).
5. Privacy: Data safety form matches what the app collects; permissions are justified; privacy policy URL is live.
6. Store listing assets and release notes ready for each locale.

## Build and sign
- Build an App Bundle: `./gradlew :app:bundleRelease`.
- Use Play App Signing: you sign with an upload key; Google holds the app signing key. Keep the upload keystore out of git and backed up.
- Keep `mapping.txt` per release (upload to Play for deobfuscated crash reports).

## Tracks and rollout
internal → closed (alpha) → open (beta) → production. Production rollouts are staged (for example 1% → 5% → 20% → 50% → 100%) while watching Android vitals (crash and ANR rates) between steps. Halt the rollout if vitals regress.

## Automation
Gradle Play Publisher (`./gradlew publishReleaseBundle --track internal`) or fastlane `supply`. The service-account JSON is a CI secret. Uploading to production always needs a human go-ahead.

## Anti-patterns
- Re-using a `versionCode`.
- Shipping straight to 100% production.
- Losing the upload key with no reset plan.
