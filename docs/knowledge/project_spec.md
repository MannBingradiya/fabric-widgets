# Fabric Widgets — Project Specification

Working app name: **Loom Widgets** (temporary). Proposed package: `com.loomwidgets.app` (permanent once published; availability not yet checked).
Authoritative detail lives in `01_FINAL_SYSTEM_DESIGN.md` v1.2, `DATABASE_DESIGN.md` and the `PLAN_*.md` files. If this file conflicts with 01, 01 wins.

Labels: **[Assumption]** = my reading, needs your confirmation. **[Verify]** = check against current official documentation. **[Unverified]** = could not confirm.

---

# PART 1 — PRODUCT REQUIREMENTS

## 1.1 Product purpose

Fabric Widgets is a native Android app that puts realistic woven-fabric widgets on the home screen. Two materials, **Linen** (10 presets) and **Denim** (5 presets), each with a Light and a separate Dark variant. The cloth is drawn as real layered texture with hand-style stitching (running, topstitch, blanket), so a widget looks like a fabric patch sewn onto the phone rather than a flat coloured box.

Purpose: let people personalise their home screen with a distinctive, calm, tactile look, using widgets that are useful (clock, calendar, battery, weather, app shortcuts) and reliable.

Business model: free tier (both materials, 3 Linen and 2 Denim colourways) plus a one-time Pro unlock. No accounts, no ads.

## 1.2 What problems we solve

| # | Problem | How the product solves it |
|---|---|---|
| P1 | Most widget apps look flat, glossy or generic; few offer a natural, textile look | A fabric engine renders cloth, folds, weave, thread gaps and stitches, so each widget looks like real material |
| P2 | Widgets from the same family often share one style, so users cannot make each widget different | Every placed widget has its own saved configuration (fabric, shade, stitch, options) |
| P3 | Widget previews in apps often differ from what appears on the launcher | One Fabric Engine produces both the in-app preview and the launcher image |
| P4 | Many widget apps fake behaviour (toggles that do nothing, invented data) | Honest capability tiers: toggles open the real settings panel, unavailable data shows "unavailable" |
| P5 | Fabric textures can make text hard to read | A contrast guard adjusts text lightness to meet minimum contrast (5.0 primary, 4.7 secondary, 3.2 accent graphics) |
| P6 | Widgets drain battery with constant updates | Widgets read cached snapshots only, update by events and deferrable work, no per-second updates |
| P7 | Heavy apps need accounts and cloud services | No accounts; a thin backend only for weather and purchase verification |

**[Assumption]** The reference competitor is the Glass Widgets app (from earlier project notes). Problems P1 and P2 are drawn from the design goals in the files; they have not been validated with user research. Do some before launch.

## 1.3 What the product does (functionality)

1. **Catalogue:** browse widget definitions by category (clock, calendar, battery, weather, app shortcut; more in later versions).
2. **Customise with live preview:** choose material (Linen/Denim), appearance (Light/Dark/System), colourway, shade, texture intensity, weave scale, zoom, stitch style and colour, font (5 families), and per-family options.
3. **Place on home screen:** through Android's real pin-widget flow; each placement becomes an independent instance with its own config.
4. **Widgets:** clocks (analog, digital, oval, day), calendar/date, battery, weather, app shortcut.
5. **Weather:** by manual city (default, no permission) or optional "Use my location" (approximate, foreground only); cached; shows "updated at" when stale.
6. **Presets and favourites:** save a configuration as a preset (Pro) and favourite widgets.
7. **Free and Pro:** one-time purchase through Google Play Billing; works offline once purchased; restore on reinstall.
8. **Settings and transparency:** theme, units, default city, permission status, cache clear, Licences screen (texture and font credits), privacy information.
9. **Reliability behaviours:** survives process death and reboot, cleans up when a widget is removed, shows a fallback (solid colour plus hem) instead of a blank widget.

## 1.4 Jobs to be done

Written as "when I… I want… so I can…". **[Assumption]** These reflect the product design; confirm with real users.

| Job | Statement |
|---|---|
| J1 Personalise | When I set up my phone, I want my home screen to look warm and tactile, so I can enjoy using it and feel it is mine |
| J2 Differentiate | When I place several widgets, I want each to have its own fabric and colour, so my screen looks designed, not duplicated |
| J3 Trust the preview | When I customise a widget, I want the preview to match what I will get, so I do not waste time re-doing it |
| J4 Glance information | When I look at my phone, I want to see time, date, battery and weather clearly, so I do not have to open apps |
| J5 Launch quickly | When I need an app, I want a shortcut widget with that app's own icon, so I can open it in one tap |
| J6 Stay private and light | When I use widgets, I want no sign-up, minimal permissions and low battery use, so I can trust the app |
| J7 Pay once | When I like the app, I want to unlock everything once, without a subscription, so costs are predictable |
| J8 Recover | When I switch phones or reinstall, I want my purchase restored, so I do not lose what I paid for |

## 1.5 Scope

**In scope for v1.0:** 22 core definitions (12 in the v0.9 closed-test build, 10 more in v1.0), Linen and Denim with Light/Dark, Free/Pro, weather by city or coarse location, presets, favourites, Licences screen.

**v1.0.1:** 12 stretch definitions plus bundled wallpapers.

**Later waves (155 remaining definitions of 189 total):** more local widgets, photos and folders, calendar agenda, contacts, device info, music, Bluetooth battery, sensors. Each wave needs its own feature spec and permission review first.

**Out of scope:** user accounts, cloud sync, ads, in-app builder, remote wallpaper service, custom launcher, privileged system operations. Widgets are not placed silently; Android requires user confirmation.

## 1.6 Success criteria

| Area | Criterion |
|---|---|
| Quality | Crash-free sessions 99.5% or higher in closed testing; no blank widgets in any failure path |
| Visual parity | Native render matches prototype exports for 3 presets x 3 stitch styles |
| Readability | Contrast guard passes for every shipped preset x appearance |
| Performance | Cold start under 2.0 s on the reference device; bake time 100 ms or less for a 4x2 widget (budgets, to be validated in spikes) |
| Reliability | Config survives restart and reboot; widget removal leaves no leftover data |
| Compliance | Data safety and privacy policy match the code; licence ledger complete |
| Business | Free-to-Pro purchase flow works, including restore and the backend-down case **[conversion targets not defined]** |

---

# PART 2 — TECHNICAL DESIGN

## 2.1 Tech stack (versions verified 10 Dec 2026 unless marked)

**Android**

| Item | Choice |
|---|---|
| IDE | Android Studio Quail 3 (stable) |
| Android Gradle Plugin / Gradle / JDK | 9.3.x (use 9.3.2 or newer) / 9.5.0 or newer / 17 |
| Language | Kotlin 2.4.20 (confirm AGP built-in Kotlin and KSP/Hilt compatibility on first sync) |
| SDK levels | compileSdk 36, targetSdk 36, minSdk 31 |
| UI | Jetpack Compose (UI 1.13.1) with Material 3 (1.5.0), custom tokens, dynamic colour off |
| Widgets | Glance 1.2.0 (glance-appwidget) plus AndroidRemoteViews for live clocks |
| Storage | Room 2.8.5, DataStore 1.2.1 |
| DI | Hilt (Dagger 2.60 seen; confirm) |
| Background | WorkManager 2.12.0 (confirm on Google Maven) |
| Navigation | Navigation Compose 2.10.2 |
| Network | Retrofit 3.0.0, OkHttp 5.4.0, kotlinx.serialization (version unverified) |
| Billing | Play Billing Library 9.1.0 |
| Other | KSP 2.3.x, Coroutines/Flow, Coil, MockK, JUnit (versions unverified) |

**Backend**

| Item | Choice |
|---|---|
| Framework | Spring Boot 4.2.0 (use `RestClient`; `RestTemplate` is deprecated in 4.2) |
| Language/JDK | Java 25 (LTS) |
| Build | Gradle 9.5.1 or newer |
| Database | PostgreSQL 18.7, Flyway (version managed by Spring Boot) |
| Other | In-memory cache (e.g. Caffeine), rate limiting, ES256 JWT signing (versions unverified) |

**Tooling:** Git/GitHub, Postman, Docker for local PostgreSQL, Python 3 with Pillow/NumPy for the texture pipeline, Claude Code (Pro), physical test devices (Pixel, Samsung, one aggressive-battery OEM).

## 2.2 Architecture

Clean Architecture with MVVM, modular, local-first. Compose UI observes ViewModel state (StateFlow). ViewModels call use cases and repositories; repositories use Room, DataStore, the network client and platform adapters. The UI never calls services directly.

```mermaid
flowchart TB
  U[User] --> UI[Compose UI]
  UI --> VM[ViewModels]
  VM --> REPO[Repositories]
  REPO --> ROOM[(Room)]
  REPO --> DS[(DataStore)]
  REPO --> NET[Retrofit client]
  NET --> BE[Spring Boot backend]
  BE --> WX[Weather provider]
  BE --> PLAY[Play Developer API]
  VM --> FE[Fabric Engine]
  FE --> CACHE[(Bitmap cache)]
  FE --> WID[Widget renderers]
  WID --> L[Android Launcher]
  WM[WorkManager] --> REPO
  WM --> WID
```

Key design points:
1. **Two runtimes:** the Compose app and launcher widgets (Glance/RemoteViews) share definitions, configs and the Fabric Engine, not UI code.
2. **Fabric Engine** bakes cloth into a bitmap at exact pixel size (layers: shadow, base, soft light, soft shade, fold lighting, warp streaks, weave, thread gaps, edge lines, stitches, widget alpha). One engine serves preview and widget. Bitmap LRU cache keyed by spec hash, size, density, zoom, seed. Fallback while baking: solid colour plus hem.
3. **Definition vs instance:** definitions are bundled immutable JSON; instances live in Room with their own config.
4. **Pin flow:** save pending placement, `requestPinAppWidget`, `ConfigureActivity` claims it in one transaction (or quick-pick if added from the system picker).
5. **Updates:** event-driven where possible (system clock views, battery broadcasts); WorkManager for weather and midnight date; no foreground services; periodic work is inexact.
6. **Billing:** client acknowledges first and unlocks locally; backend verifies and acknowledges idempotently as backup and returns a signed entitlement (ES256). One `EntitlementPolicy` gates features.
7. **Backend:** weather proxy (`GET /api/v1/weather`, in-memory cache, stale-on-error) and billing verify (`POST /api/v1/billing/verify`). No accounts; one table `purchase_verification`.

## 2.3 Project structure

```
fabric-widgets/
  app/            Application, MainActivity, navigation, Hilt wiring, ConfigureActivity, pin flow
  core-fabric/    FabricSpec, resolver, contrast guard, tile store, renderer, stitch engine, bitmap cache
  core-data/      Room, DataStore, repositories, EntitlementPolicy
  core-network/   Retrofit client, DTOs
  core-design/    tokens (Linen/Denim x Light/Dark), typography, Compose components
  feature/        packages: home, catalog, detail, favourites, settings, paywall
  widgets/        definitions and renderers, packages by family
fabric-backend/   separate repository (Spring Boot)
```

Rules: split a module only when build time or ownership forces it; widgets render from precomputed snapshots; platform APIs sit behind adapter interfaces.

Ownership: Dev A (3 years Android) owns `core-fabric`, widget rendering and Glance reviews. Devs B and C (Java/Spring Boot) own the backend first, then `core-data`, `core-network`, workers and billing. Compose screens are shared.

## 2.4 Data design (summary)

Room v1 tables: `widget_instance`, `widget_config`, `pending_placement`, `instance_file`, `user_preset`, `favorite`, `weather_snapshot`. Tier 2 tables (notes, tasks, counters, countdowns) arrive by migration 1 to 2 in v1.0.1 **[columns are a proposal]**. JSON payloads carry `schemaVersion` with a `ConfigMigrator`. No destructive migrations. DataStore holds material, appearance, zoom, wallpaper adjustments, units, default city, installId, entitlement cache, onboarding flag. Backend table: `purchase_verification` (token hash unique). Full detail in `DATABASE_DESIGN.md`.

## 2.5 Engineering requirements

| Area | Requirement |
|---|---|
| Platform | API 36: handle edge-to-edge insets, predictive back, large-screen resizing; test on tablet/split-screen **[Verify against Android 16 behaviour-changes page]** |
| Quality | Unit tests (resolver, contrast guard, ConfigMigrator, EntitlementPolicy), DAO and migration tests, golden tests for the engine, widget lifecycle tests, permission-flow tests, billing tests with Play test accounts |
| Performance | Cold start under 2.0 s; bake 100 ms or less for 4x2; widget updates without transaction-size errors |
| Security | HTTPS only; no secrets in the APK; R8 on with keep rules; no coordinates or tokens in logs; app-private storage |
| Privacy | Manual city by default; coarse foreground location only if the user opts in; Data safety and privacy policy match the code |
| Permissions | Only those needed: `INTERNET`, `ACCESS_NETWORK_STATE`, optional `ACCESS_COARSE_LOCATION`; no `QUERY_ALL_PACKAGES`; no background location |
| Accessibility | Font scaling, content descriptions, 48 dp touch targets, contrast guard |
| Assets and licences | Own photography preferred, CC0 as fallback; licence ledger and in-app Licences screen; prototype assets are not releasable; Pinterest images are look references only |
| Documentation | 01 is authoritative; keep decisions logged; no deadline or date targets in any file |

## 2.6 Release requirements

Individual Play developer account (requested, not approved); a closed test may be required for new personal accounts before production **[Verify numbers]**; signed AAB, targetSdk 36; accurate store listing with real screenshots; privacy policy URL; Data safety form; content rating; ads declaration (none); in-app product declaration (one-time Pro); Play technical-quality thresholds **[Verify]**.

## 2.7 Delivery (versions, effort in dev-days, no dates)

| Version | Content | Effort |
|---|---|---|
| v0.1 | Foundation and spikes S1 to S8 | 6 |
| v0.5 | Vertical slice: engine, one clock widget, pin flow, weather endpoint | 18 |
| v0.9 | 12 definitions, core screens, Free/Pro, closed-test build | 28 |
| v1.0 | 22 core definitions, Play-ready | 14 |
| v1.0.1 | 12 stretch definitions, wallpapers, DB migration | 10 |
| v1.1+ | Capability waves (155 definitions) | re-estimate after v1.0 |

Details per version are in `PLAN_00_OVERVIEW.md` to `PLAN_06_V1.1_PLUS_WAVES.md`.

## 2.8 Open items

1. Original 02 to 06 and the prototype HTML still need to be merged (preset colours, accent table, 12 stretch definition names, wave split of the 155, Pro gate list).
2. Weather provider and backend hosting not chosen.
3. Whether the backend stores the raw purchase token (encrypted) for server-side refund detection.
4. Package and app name availability on Play.
5. Play closed-test requirement for your account type.
6. Unverified library versions (coroutines, serialization, Coil, MockK, androidx.hilt, backend JWT/cache libraries) and the Compose BOM number to pick from the official mapping page.
