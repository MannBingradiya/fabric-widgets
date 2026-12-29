# Architecture — Fabric Widgets

Derived only from `docs/knowledge/`. `01_FINAL_SYSTEM_DESIGN.md` v1.2 is authoritative; if this file differs, 01 wins. Labels: **[Verify]** = check official docs, **[Source needed]** = data missing from the knowledge files, **[Assumption]** = my reading, to confirm.

## 1. Style
Clean Architecture with MVVM, modular, local-first, no accounts (01 §1, project_spec §2.2). Compose UI observes ViewModel state (`StateFlow`); ViewModels call use cases and repositories; repositories use Room, DataStore, the network client and platform adapters.

## 2. Layers and dependency rule
Dependencies point inward.

| Layer | Contents |
|---|---|
| UI | Compose screens; widget renderers (Glance / RemoteViews) |
| Presentation | ViewModels, UI state |
| Domain | Use cases, `EntitlementPolicy`, repository interfaces, models |
| Data | Room, DataStore, Retrofit client, platform adapters |

Rules (01 §4):
- The UI never calls Android services, the network or Room directly.
- Platform APIs sit behind adapter interfaces (battery, Bluetooth where used, calendar, package manager, app-widget, alarm).
- The Fabric Engine is the only code that draws cloth.
- Split a module only when build time or ownership forces it.

## 3. Modules (`fabric-widgets`)
| Module | Contents (01 §4) |
|---|---|
| `app` | Application, MainActivity, navigation, Hilt wiring, ConfigureActivity, pin flow |
| `core-fabric` | FabricSpec, resolver, contrast guard, tile store, renderer, stitch engine, bitmap cache |
| `core-data` | Room, DataStore, repositories, EntitlementPolicy |
| `core-network` | MET Norway weather client on `HttpURLConnection` (no Retrofit; #150, `docs/decisions/WEATHER_SOURCE.md`), parser, `RoundedLocation` |
| `core-design` | Tokens (Linen/Denim × Light/Dark), typography, Compose components |
| `feature` | Packages: home, catalog, detail, favourites, settings, paywall |
| `widgets` | Definitions and renderers, packages by family |

Allowed module dependencies (not specified in the knowledge files; confirmed by the user for F1): `app` → all; `feature` → `core-design`, `core-data`, `core-fabric`, `widgets` (definitions); `widgets` → `core-fabric`, `core-data`, `core-design`; `core-data` → `core-network`; `core-fabric`, `core-network`, `core-design` → no app modules.

Current state (F1): all 7 modules exist with their build files and dependency graph. Hilt is wired in `:app` (`FabricApp`, `MainActivity`). `core-data` has Room schema v1 (7 tables, exported to `core-data/schemas`), DAOs, `WidgetRepository`, `ConfigMigrator` and Hilt bindings (v0.5 D1, #66; `docs/features/core-data.md`), plus WorkManager and kotlinx.serialization. `core-fabric` has colour resolution and the contrast guard (v0.5 E2, #68) and the Fabric Engine with off-thread bake and bitmap cache (v0.5 E1, #70) and bundled CC0 texture tiles (v0.5 E3, #72); `docs/features/core-fabric.md`. `core-design` holds the four app token sets and `FabricAppTheme`; `feature` holds the app shell, Settings and Licences (U1a, #122; `docs/features/feature.md`). The other library modules hold no code yet. The debug-only F4 `:spike` sandbox was deleted after W1 (#87).

## 4. Two runtimes
The Compose app and the launcher widgets (Glance plus `AndroidRemoteViews` for live clocks) run separately. They share definitions, configs and the Fabric Engine, not UI code. Widgets read cached snapshots only and never do network or heavy work on the render path. Interaction: text input opens a small activity; toggles use callbacks; no sliders (use −/+); no seconds in widgets (01 §5).

Definition vs instance: a definition is a bundled immutable JSON catalogue entry (e.g. `clock-an0`); an instance is one placement mapped to an `appWidgetId`, with its own `widget_config`. One `AppWidgetProvider` per family × size class (about 12 to 15 for v0.9), `SizeMode.Exact`.

## 5. Fabric Engine
One engine bakes cloth into a bitmap at exact pixel size and serves both preview and widget (01 §6, 02).
- Fixed layer order: shadow, base, soft light, soft shade, fold lighting, warp streaks, weave, thread gaps, edge lines, stitches, widget alpha.
- Parameters: weave scale w 0.7 (0.4–1.4), zoom z 1 (0.5–2.4), texture intensity t 0.9 (×1.25 in dark). Per-instance offset = stable hash of the instance id (0–420 dp), shared by layers 4–7.
- Stitches: Running (Linen default), Topstitch (Denim default), Blanket, None. Light direction (−0.45, −0.89). `rrAt`/`rnd(i)` functions **[Source needed: original 02 §4.5]**.
- Colour resolution: preset → shade ±30% → user overrides → secondary = ink blended 30% toward base → contrast guard (lightness only). Guard minimums: 5.0 / 4.7 / 3.2.
- Cache: LRU keyed by (resolved hash, widthPx, heightPx, density, zoom, seed). Bake on `Dispatchers.Default`, budget ≤100 ms for 4x2. On a miss, draw solid base plus hem, then update. Never blank.
- Numeric constants must be diffed against the original 02 before coding (01 §6 note).

## 6. Data
- **Room v1** (DATABASE_DESIGN §2): `widget_instance`, `widget_config`, `pending_placement`, `instance_file`, `user_preset`, `favorite`, `weather_snapshot`. Tier 2 tables (`note`, `task`, `counter`, `countdown`) arrive by migration 1→2 in v1.0.1 (columns are a [Proposal]).
- **DataStore:** material, appearance, fabricZoom, wallpaper adjustments, weatherUnit, defaultWeatherLocation, installId, entitlement, onboardingDone.
- JSON payloads carry `schemaVersion`; `ConfigMigrator` upgrades at read time; unknown keys are ignored; invalid values are clamped.
- Migrations are explicit; no destructive fallback; schema JSON is exported and committed.
- Backup: Room and DataStore, excluding entitlement, installId and caches. `appWidgetId` is remapped on restore.
- Files: baked bitmaps and tiles in the app cache directory.

## 7. Key flows
- **Pin:** Detail → save `pending_placement` (expires in 2 min) → `requestPinAppWidget` → launcher starts `ConfigureActivity` with `appWidgetId` → create instance + config in one transaction → `RESULT_OK` → `onUpdate` renders. With no fresh pending (system picker): quick-pick, then save. Cancel → `RESULT_CANCELED`.
- **Update** (01 §9): clocks are system-driven; calendar uses a midnight worker plus date/time-zone events; battery uses power events plus a 15-min worker; weather uses a 30–60 min worker with network constraint and backoff (expedited on tap); shortcuts update on user action. No foreground services; periodic work is inexact; show "updated at" when stale.
- **Removal:** `onDeleted` → delete rows (cascade) → delete files and evict cached bitmaps → cancel the family's worker when no instance remains. `reconcile` marks stale rows `ORPHANED` and deletes them on a later pass.
- **Billing** (01 §12): launch flow → **client acknowledges immediately** and unlocks locally → when online, `POST /api/v1/billing/verify` → server verifies, dedupes by SHA-256 of the token, acknowledges idempotently, returns an ES256-signed entitlement → re-verify at most daily → on refund, lock Pro but keep settings. All gating goes through `EntitlementPolicy` (`:widgets`). Built so far (M1a, #160): the gates, the cached state and the Paywall, with a debug fake store; Play Billing comes in M1b and verification in M2 (`docs/features/billing.md`).

## 8. Backend (`fabric-backend`)
**Firebase**, separate repo `MannBingradiya/fabric-backend` (decision D5, `docs/decisions/D5_BACKEND_FIREBASE.md`; replaces Spring Boot and PostgreSQL from 05). Cloud Functions 2nd gen in TypeScript behind a Firebase Hosting rewrite of `/api/v1/**`, Firestore, Secret Manager, Cloud Scheduler. Built in its own repo; the app connects later through `core-network` (Retrofit); until then the app works offline-first without it. The app-facing contract is unchanged:
- `GET /api/v1/weather?lat&lon` or `?q`: coordinates rounded to 1 decimal; cache in instance memory plus a shared Firestore document; fresh TTL 20 min and stale-on-error up to 3 h [Proposal]; single-flight per key (in-instance promise plus Firestore lease); returns `usEpaIndex` and `pm25`.
- `POST /api/v1/billing/verify`; optional `GET /api/v1/billing/status`; `GET /api/v1/health`.
- Rate limits [Proposal]: 30/h per install, 300/h per IP (Firestore counters keyed by an HMAC, no raw id or IP stored). From v0.9, App Check (Play Integrity) header `X-Firebase-AppCheck`.
- One error shape `{ "error": { "code", "message", "retryAfterSeconds" } }`.
- One collection `purchase_verifications`, document id = SHA-256 of the token (unique by id); append-only migration scripts replace Flyway. Firestore rules deny all app access.
- Weather provider: WeatherAPI.com (D1). Platform: Firebase (D5). Region and budget: **open** (D2).

## 9. Cross-cutting
- **Errors** (01 §14): cached weather with "updated at"; rate limit → cache plus `retryAfterSeconds`; no network and no cache → "Weather unavailable", tap to retry; bake missing → base plus hem; invalid config → block save on write, clamp on read; migration failure → recover without erasing data; billing unreachable → local Play state still grants Pro. Retry only transient failures, with exponential backoff.
- **Offline:** the app works offline; Pro works offline once purchased.
- **Security:** HTTPS only; no provider key in the APK; R8 on with keep rules for Glance and serialization; app-private storage; no tokens or coordinates in logs.
- **Logging:** Timber 5.0.1 (installed in #48; `DebugTree` planted by `LogSetup` in debuggable builds); every module adds it with its first code; every function logs; `v`/`d`/`i` stripped from release by R8; release keeps `w`/`e` through a redacting `ReleaseTree`. Production destination and on-device log file deferred to before go-live (#46). Rules: `docs/logging.md`.
- **Privacy:** manual city by default; coarse foreground location only on opt-in (#152: rationale first, refreshed when the app opens, only the rounded place is stored and sent to MET Norway); the privacy policy and Data safety form match the code.
- **Permissions:** `INTERNET`, `ACCESS_NETWORK_STATE`, optional `ACCESS_COARSE_LOCATION`. No `QUERY_ALL_PACKAGES`: the app shortcut sees launcher apps through a launcher-intent `<queries>` in the widgets manifest (W3c); no background location. Libraries add four install-time permissions, approved by the user (#146): `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE` (WorkManager) and `<package>.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (androidx core). Anything else needs approval: `PermissionAllowlistTest` in `:app` (Robolectric, merged manifest) fails on any other permission and on `READ_CALENDAR`, `ACCESS_FINE_LOCATION`, `ACCESS_BACKGROUND_LOCATION`, `QUERY_ALL_PACKAGES` or `POST_NOTIFICATIONS`. Location request flows (deny, permanently deny, grant, return from settings) are tested with the weather work.
- **Accessibility:** font scaling, content descriptions (including baked numerals), 48 dp targets, contrast guard.
- **CI and code quality:** GitHub Actions `ci.yml` (detekt, ktlint, build, unit tests, Android Lint, JaCoCo coverage, debug APK artifact, "CI Gate") and `repo-rules.yml` (branch direction, PR title, linked issue, `docs/knowledge/` guard, Room schema check, gitleaks, docs-sync warning, "Rules Gate"). Details: `docs/features/ci.md`.
- **API 36** [Verify against the Android 16 behaviour-changes page]: enforced edge-to-edge insets; predictive back (use `BackHandler`, no `onBackPressed()` override); orientation/resizability locks ignored on large screens; inexact background work; 16 KB page size for any native dependency.

## 10. Build order by version
| Version | Content |
|---|---|
| v0.1 | Project setup (7 modules, Hilt, Room schema export, CI), backend skeleton, spikes S1–S8 |
| v0.5 | Fabric Engine, contrast guard, tiles, golden harness, Room v1, pin flow, `clock-an0`, weather endpoint in staging |
| v0.9 | 12 definitions, all screens, EntitlementPolicy, billing plus `/billing/verify`, workers, closed-test build |
| v1.0 | 22 core definitions, accessibility, launcher matrix, Play forms, listing |
| v1.0.1 | 12 stretch definitions, wallpapers, Room migration 1→2 |
| v1.1+ | Capability waves (155 definitions), each with its own feature spec |

## 11. Open items
1. SDK levels: compile 37 / target 36 / min 31 (decided). This differs from 01 §3 (compileSdk 36) because `core-ktx` 1.19.1 requires compileSdk 37. targetSdk 36 still governs Android 16 behaviour.
2. Package name: decided, `com.widgets.widgetsapp`.
3. Weather provider decided (WeatherAPI.com, D1); backend platform decided (Firebase, D5); region and budget open (D2).
4. Raw purchase-token storage: decided, hash only plus the Voided Purchases API (D3).
5. Play closed-test requirement for the account type [Verify].
6. [Source needed]: preset hex values, accent table, `rrAt`/`rnd(i)`, 12 stretch definition names, wave split of the 155, Pro gate list.
7. Module dependency graph (§3): confirmed.
8. Version mismatches recorded in `AGENTS.md`: JDK, Kotlin, git and Android Studio decided (backend tools live in `fabric-backend`, D5); Compose BOM mapping still [Verify] (C5).
9. Production log destination (Crashlytics, Sentry or Play vitals only) and on-device log file: decide before go-live (#46).
