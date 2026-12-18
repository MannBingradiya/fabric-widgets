# Logging (built part)

Rules: `docs/logging.md` (`POLICY_FILES.md` §12). This file describes only what is built.

## Purpose
Plant Timber once at app start so every module can log with `Timber.v/d/i/w/e`.

## Modules and key files
| File | Role |
|---|---|
| `app/src/main/java/com/widgets/widgetsapp/logging/LogSetup.kt` | `LogSetup.plant(debuggable)`: plants `Timber.DebugTree` in debuggable builds (once), logs app start at `i` |
| `app/src/main/java/com/widgets/widgetsapp/FabricApp.kt` | Calls `LogSetup.plant` in `onCreate()` with `FLAG_DEBUGGABLE` |
| `gradle/libs.versions.toml` | `timber` 5.0.1 |

## Workflow
1. App process starts, `FabricApp.onCreate()` runs.
2. Debuggable build: one `DebugTree` is planted; logs go to logcat. Release build: no tree yet, so logs go nowhere.
3. Any module that adds code adds `implementation(libs.timber)` and calls Timber directly (no wrapper).

## Data and permissions
No permission. Nothing leaves the device. Never log coordinates, city, tokens, install id or personal data (`docs/logging.md` §5).

## Tests
`app/src/test/java/com/widgets/widgetsapp/logging/LogSetupTest.kt`: debuggable plants one `DebugTree`; planting twice keeps one; release plants none. `app` sets `unitTests.isReturnDefaultValues = true` so `DebugTree` runs on the JVM.

## Known limits
- Not built yet: redacting `ReleaseTree`, R8 rule stripping `v`/`d`/`i` [Verify on AGP 9.3.3], production destination and on-device log file (deferred to before go-live, #46).
