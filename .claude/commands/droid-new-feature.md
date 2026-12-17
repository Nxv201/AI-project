---
description: Build an Android feature end to end (spec, plan, test-first build, review)
argument-hint: <feature description>
---

Build this Android feature: $ARGUMENTS

Follow these stages in order. Do not skip a gate; if a gate fails, fix and re-check before moving on.

1. **Define**: Restate the feature as user stories with Given/When/Then acceptance criteria. List open questions and ask them before going further if any answer would change the design.
   Gate: acceptance criteria agreed.
2. **Design**: If the feature adds a module, a new data source, or changes navigation, use the `android-architect` agent to update `docs/architecture.md`.
3. **Plan**: Use the `android-planner` agent to write `docs/plans/<date>-<feature>.md`.
   Gate: every task has a check (test or Gradle command).
4. **Build**: For each task in order:
   - write the failing test first (`android-test-engineer` agent for non-trivial tests),
   - implement the smallest change that passes (use `compose-ui-expert` for UI tasks),
   - run the task's check, then tick it in the plan,
   - commit with a clear message.
   Gate: `./gradlew testDebugUnitTest lint` passes.
5. **Verify**: Build and install the debug app if a device or emulator is available, and walk through each acceptance criterion. Run instrumented tests for Room migrations or UI flows that need a device.
6. **Review**: Use the `android-code-reviewer` agent on the branch diff. Fix every Blocker and Should fix.
   Gate: verdict APPROVE.
7. **Report**: Summarize what changed, tests added, commands run with results, and anything left for the user.
