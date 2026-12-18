---
name: feature-logging
description: How app logging is set up in fabric-widgets (Timber, LogSetup, DebugTree in debug builds). Use when adding logs to code, when logs do not appear in logcat, or when touching FabricApp or LogSetup.
---

# Logging

Source of truth for what is built: `docs/features/logging.md`. Rules for every code change: `docs/logging.md`.

## Key files
- `app/src/main/java/com/widgets/widgetsapp/logging/LogSetup.kt` (+ `app/src/test/.../logging/LogSetupTest.kt`)
- `app/src/main/java/com/widgets/widgetsapp/FabricApp.kt`

## Workflows
- Add logs: add `implementation(libs.timber)` to the module, call `Timber.v/d` on entry, `Timber.w/e(e, ...)` on failures. No `android.util.Log`, no wrapper.
- No logcat output: check the build is debuggable; release builds plant no tree yet (#46).
- Tests that assert logs: plant a fake `Timber.Tree`, `Timber.uprootAll()` in `@After`.
