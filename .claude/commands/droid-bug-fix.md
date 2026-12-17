---
description: Fix an Android bug by finding the root cause, writing a regression test, then fixing
argument-hint: <bug description, stack trace, or issue link>
---

Fix this bug: $ARGUMENTS

1. **Reproduce**: Use the `android-debugger` agent. Record steps, device/API level, build variant, and the full stack trace or ANR trace.
2. **Root cause**: Find the cause, not the symptom. Write it down in one or two sentences with the evidence.
3. **Regression test**: Write a test that fails because of the bug (unit test if possible, otherwise Robolectric or instrumented). Run it and confirm it fails for the right reason.
4. **Fix**: Make the smallest change that makes the test pass. Do not refactor unrelated code in the same change.
5. **Verify**: Run `./gradlew testDebugUnitTest lint` and the reproduction steps again. If the bug was release-only (R8, minification), verify on the release build.
6. **Review**: Use the `android-code-reviewer` agent on the diff.
7. **Report**: root cause, fix, test, and commands run with results.

If three fix attempts fail, stop and report what was learned instead of continuing to guess.
