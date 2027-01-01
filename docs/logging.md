# Logging — Fabric Widgets

The rule for application (code) logs in the Android app. `POLICY_FILES.md` §12 and `AGENTS.md` make it mandatory for every code change. Privacy rules come from `docs/knowledge/01_FINAL_SYSTEM_DESIGN.md` §11, §14 and §15 and `project_spec.md`; if this file differs, 01 wins.

Status: decided, not built. Timber is **not installed yet**: the first code task that needs logging adds it (ask first, `POLICY_FILES.md` §10). Once built, `docs/features/logging.md` and the `feature-logging` skill describe the code.

## 1. Tool
- **Timber** (`com.jakewharton.timber:timber`, version **[Verify]** at install). Every module calls Timber directly; no wrapper class and no new Gradle module.
- Trees are planted once, in `FabricApp.onCreate()`:
  - debug builds: `Timber.DebugTree` (logcat);
  - release builds: a `ReleaseTree` that keeps only `w` and `e`, redacts (§5), and forwards to the production destination once it is chosen (§7). Until then it forwards nowhere.
- Release builds strip `Timber.v`, `Timber.d` and `Timber.i` with an R8 `-assumenosideeffects` rule **[Verify on AGP 9.3.3]**, so per-function logs cost nothing in production.
- Never call `android.util.Log` or `println` directly.

## 2. Coverage: every function
Decided by the user: every function logs.
- Every non-trivial function logs entry at `Timber.v` or `Timber.d`, with its non-sensitive inputs (ids, sizes, enum values, counts).
- Every function that can fail logs the failure at `w` or `e`, with the exception as the first argument: `Timber.e(e, "bake failed for %s", definitionId)`.
- Exempt: one-line getters, data-class members, generated code, `@Composable` preview functions.
- Hot paths (Fabric Engine bake layers, render loops, `@Composable` functions that recompose): log once per call of the outer function, not per pixel, layer step or recomposition.

## 3. Levels
| Level | Use | In release |
|---|---|---|
| `v` | Function entry and fine detail | stripped |
| `d` | Values useful when debugging, decisions taken | stripped |
| `i` | Lifecycle: app start, worker start/end, widget added/removed, purchase state change | stripped |
| `w` | Recovered problem or fallback used (cache served, bake fallback, retry scheduled, value clamped) | kept |
| `e` | Failed operation or error the user can see | kept |

## 4. Points that must always log (in addition to §2)
- App start and any uncaught exception.
- Each WorkManager worker: start, success, retry and failure, with the reason.
- Each network call: endpoint name, HTTP status, duration, error type. Never the request or response body.
- Billing: each state change and the result code.
- Glance/widget updates: failure and the fallback used ("never blank").
- Room/DataStore: migration and read/write failures; config values clamped on read.
- Every `catch` block: `w` or `e` with the exception. No empty catch.

## 5. Privacy (never log)
- Coordinates (raw or rounded), city name, purchase tokens or their hashes, install id, entitlement token, API keys, any personal data or user-entered text (notes, tasks).
- Log ids and categories instead: `definitionId`, `appWidgetId`, material, theme, size class, HTTP status, error class.
- `ReleaseTree` also redacts values that look like coordinates or tokens, as a backstop. It does not replace the rule above.

## 6. Tests
Code that adds logging follows `POLICY_FILES.md` §11. When the logging code is built: unit tests for `ReleaseTree` level filtering and redaction; failure-path tests may plant a fake `Timber.Tree` and assert that an `e` or `w` entry was written.

## 7. Deferred until just before go-live (issue #46)
Decided by the user: not built now, tracked in #46.
1. **Decided for the closed test (user, R1a #166): Play Console vitals only** (no crash SDK, no Data safety change). Revisit before v1.0. Production destination for release-build `w`/`e` logs and crashes. Options: Firebase Crashlytics, Sentry, Play Console vitals only. A third-party service changes the Play Data safety form and the privacy policy and needs explicit approval (`POLICY_FILES.md` §10.5); its merged-manifest permissions must be checked against §7. PLAN_03 R1 lists crash reporting for the closed test, so decide by then at the latest **[Assumption]**.
2. On-device rolling log file in app-private storage, plus a "Share diagnostics" item in Settings (approved in principle; not yet in `04_SCREENS_AND_FLOWS.md`).
3. R8 mapping upload for readable stack traces, if the chosen tool needs it.
4. Backend (`fabric-backend`, Firebase, D5): structured logs without personal data (05 §6) through the `firebase-functions` logger to Cloud Logging; rules in that repo's `docs/logging.md`.

Note for item 1: with the backend on Firebase (D5), Crashlytics would reuse the same Firebase project. It still needs explicit approval and a Data safety update.
