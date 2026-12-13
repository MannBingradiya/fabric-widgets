# Fabric Widgets — Final System Design (01) v1.2

Status: authoritative. Supersedes `Fabric_Widgets_Linen_Denim_System_Design.md` (the older SDD) and 01 v1.1.
Date of this revision: 2026-12-09.
Working app name (temporary): **Loom Widgets**. Proposed package name: `com.loomwidgets.app` (permanent once published; name availability on Google Play has NOT been checked).

Marker legend: **[Verify]** = could not be confirmed from the project files; check against current official documentation before relying on it. **[Proposal]** = my recommendation, not yet confirmed by you.

Source note: files 02 to 06 and the prototype HTML were not available when this revision was written. Numeric values in §6 (fabric engine) are carried from the earlier reconciled design and must be diffed against 02 before coding. Nothing in this file overrides 02 for pixel-level constants until that diff is done.

---

## 0. Change log from v1.1

1. All delivery deadlines and dates removed. The plan is expressed as versions and effort only.
2. Platform updated: compileSdk and targetSdk 36 (Android 16). minSdk stays 31 (see §3).
3. Merged the useful parts of the older SDD that 01 lacked: permission matrix, update strategy, failure matrix, privacy rules, test scenarios, diagrams (§9, §10, §14, §15, §16, Appendix B).
4. Package name and temporary app name proposed.
5. Team working pattern set to 7 days per week (your answer: "all days").
6. Weather endpoint, billing flow, module list, builder removal as already decided (§2).

---

## 1. Product

Fabric Widgets is a native Android app that puts woven-fabric home-screen widgets on a phone. Two materials, Linen (10 presets) and Denim (5 presets), each with a light and a separate dark variant. The cloth is rendered as layered graphics, then hand-drawn stitches are added. The HTML prototype is a design and parity reference only, not production code.

Core ideas:
- One **Fabric Engine** bakes cloth into a bitmap at exact pixel size and serves both the in-app preview and the launcher widget.
- Each placed widget instance has its own configuration (this fixes the prototype's per-variant sharing).
- Widgets read cached snapshots only. No per-second updates.
- No user accounts. A thin Spring Boot backend does two jobs: a cached weather proxy and Google Play purchase verification.
- Monetisation: Free (both materials: Ivory, Oatmeal, Charcoal Linen and Indigo, Midnight Denim) plus a one-time Pro unlock, gated in one place (`EntitlementPolicy`).

Scope: 257 prototype entries collapse to 189 native definitions released in waves. The 69 app-shortcut entries become one `app_shortcut` using the installed app's own icon. Honest capability tiers replace fake prototype behaviour: toggles open settings panels, compass becomes a launch tile, clipboard history becomes Saved clips.

---

## 2. Decisions (final)

| # | Topic | Decision |
|---|---|---|
| D1 | Master design | This file. Companion files 02 to 06 follow it. |
| D2 | Modules | 7 Gradle modules (§4), not about 40. |
| D3 | Backend | Mandatory thin Spring Boot service: weather proxy and purchase verification. |
| D4 | Weather API | Single `GET /api/v1/weather`. |
| D5 | Builder | Removed. Real placement via `requestPinAppWidget`. |
| D6 | DI | Hilt. |
| D7 | Cold start budget | 2.0 s on the reference device. |
| D8 | Contrast audit | 02 §6.2 is correct: 18 of 30 secondary-text cases fail. 01 v1.0's "13" was stale. Guard thresholds 5.0 / 4.7 / 3.2 (primary text / secondary text / accent graphics) are deliberately above audit thresholds 4.5 / 4.5 / 3.0 for texture headroom. |
| D9 | Billing | Client acknowledges first; server verifies and acknowledges idempotently as backup (§12). |
| D10 | Texture intensity default | 0.9 in UI and engine. |
| D11 | Slab font | Dropped from v1. Five font families ship: DM Sans, Fraunces, Jost, Nunito, DM Mono (open-licence; confirm each licence in the ledger). |
| D12 | Accent colours | Per-category accent table (03 §3) adopted as registry defaults. |
| D13 | Effort | Old 60/70/73 day figures discarded; see §18. |
| D14 | Denim in Free | Yes. |
| D15 | Dates | No deadline or target date in any file. |
| D16 | Slice of v1.0 | 22 core definitions in v1.0; remaining stretch definitions in v1.0.1. |

---

## 3. Platform and API level

| Setting | Value | Note |
|---|---|---|
| compileSdk | 36 | Android 16 |
| targetSdk | 36 | Satisfies current Play target requirements at the time of writing **[Verify at submission]** |
| minSdk | 31 (Android 12) | Confirmed earlier. If you actually meant minSdk 36, tell me; that would exclude almost all current devices. |

Why minSdk 31: widget size/responsive APIs, reconfigurable widgets and generated previews exist from Android 12 onward, so one code path serves all supported devices. Check Play Console's Android-version distribution before submission **[Verify]**.

### 3.1 Android 16 (API 36) items to design for
Run each against the official Android 16 behaviour-changes page before coding **[Verify]**:

1. Edge-to-edge is enforced for apps targeting 36; the opt-out is removed. All Compose screens and `ConfigureActivity` must handle system-bar insets.
2. Predictive back is on by default for apps targeting 36. Use `OnBackPressedDispatcher` / Compose `BackHandler`; do not override `onBackPressed()`.
3. Large-screen orientation and resizability restrictions are ignored for apps targeting 36 on large displays. Test the app and `ConfigureActivity` in split-screen and tablet sizes; do not lock orientation.
4. Background job and alarm quota behaviour changed in recent releases. Weather refresh uses WorkManager (inexact); never rely on exact timing.
5. 16 KB memory page size: apps with native libraries must support it for current Play requirements. If any dependency ships native code, verify it. **[Verify]**
6. Library versions (Compose BOM, Glance, Room, Hilt, WorkManager, Billing) must be chosen at project creation against API 36 compatibility. I am not stating version numbers because I cannot verify the current releases from the project files.

---

## 4. Architecture

Stack: Kotlin; Jetpack Compose with Material 3 and custom tokens (dynamic colour off); Glance with AndroidRemoteViews for live clocks; Room; DataStore; Hilt; Coroutines and Flow; WorkManager; Retrofit, OkHttp, kotlinx.serialization. Backend: Spring Boot, per 05.

```
fabric-widgets/
  app/            Application, MainActivity, navigation, Hilt wiring, ConfigureActivity, pin flow
  core-fabric/    FabricSpec, resolver, contrast guard, tile store, renderer, stitch engine, bitmap cache
  core-data/      Room, DataStore, repositories, EntitlementPolicy
  core-network/   Retrofit client, DTOs
  core-design/    tokens (4 sets: Linen/Denim x Light/Dark), typography, Compose components
  feature/        packages: home, catalog, detail, favourites, settings, paywall
  widgets/        definitions and renderers, packages by family
fabric-backend/   separate repository
```

Rules:
- UI never calls Android services, the network or Room directly; it goes through ViewModels and repositories.
- Platform APIs sit behind adapter interfaces (battery, bluetooth where used, calendar, package manager, app-widget, alarm).
- The Fabric Engine is the only code that draws cloth.
- Split a module only when build time or ownership forces it.

Ownership (3 developers): Dev A (3 years Android) owns `core-fabric`, widget rendering and reviews all Glance/RemoteViews changes. Devs B and C (Java/Spring Boot background, new to Android) own `fabric-backend` first, then `core-data`, `core-network`, update coordination and billing. Compose screens are shared. Everyone is new to Glance. Claude Code writes repetitive code (DTOs, DAOs, registry tests, golden-test harness); humans review Fabric Engine maths and billing logic line by line.

---

## 5. Widget engine and flows

**Definition vs instance.** A definition is a catalogue entry (e.g. `clock-an0`). An instance is one placement on a home screen, with its own `widget_config`, mapped to an Android `appWidgetId`.

**Providers.** One `AppWidgetProvider` per family x size class (about 12 to 15 receivers for v0.9). Sizing is `SizeMode.Exact` so cloth is baked at real pixel size.

**Pin flow**
1. User customises a widget in Detail and taps "Add to home screen".
2. App saves `pending_placement` (definition, fabric, config, provider, expires in 2 minutes).
3. App calls `AppWidgetManager.requestPinAppWidget`.
4. Launcher confirms and starts `ConfigureActivity` with `appWidgetId`.
5. `ConfigureActivity` finds a fresh pending placement for that provider and, in one transaction, creates `widget_instance` and `widget_config`.
6. If none exists (added from the system picker), show a quick-pick of variants and fabric swatches, then save.
7. Return `RESULT_OK`; the provider's `onUpdate` reads instance + config and renders. Cancel returns `RESULT_CANCELED`.

**Render path.** Resolve fabric, then check the LRU bitmap cache keyed by (resolved hash, widthPx, heightPx, density, zoom, seed). Hit: hand the bitmap to the widget as background. Miss: draw a solid base colour with a one-line hem, enqueue a bake on `Dispatchers.Default`, update again when ready. Dynamic text uses native widget text; live time uses `TextClock` (digital) or `AnalogClock` (hands) over the baked dial. Large decorative numerals may be baked with a content description.

**Interaction model.** Text input opens a small activity; toggles use callbacks; no sliders (use -/+ buttons); no seconds display in widgets.

**Cleanup.** On widget deletion, remove the mapping, instance files and cached bitmaps; cancel work when no instance of a family remains. Handle stale IDs after restore or reinstall by remapping.

```mermaid
flowchart TD
  A[Browse Catalog] --> B[Select Definition]
  B --> C[Load Default or Saved Config]
  C --> D[Preview via Fabric Engine]
  D --> E[Customise]
  E --> F[Validate]
  F --> G[Save pending_placement]
  G --> H[requestPinAppWidget]
  H --> I[ConfigureActivity gets appWidgetId]
  I --> J[Create instance + config in one transaction]
  J --> K[Render widget]
  K --> L{Widget removed?}
  L -->|No| K
  L -->|Yes| M[Cancel work, delete files, drop mapping]
```

---

## 6. Fabric Engine (cloth, texture, finish)

Values below come from the earlier reconciled 02-based design. Diff against 02 before coding.

Layer order (fixed):

| # | Layer | Native mapping |
|---|---|---|
| 0 | Shadow | Two blurred rounded-rect shadows in a 6 to 12 dp margin, then clear patch area |
| 1 | Base colour | Preset base with background-opacity alpha |
| 2 | Soft light | Radial ellipse 130% x 80%, centre (22%, 0), white alpha 0.34 to transparent at 58% |
| 3 | Soft shade | Radial ellipse 110% x 90%, centre (90%, 115%), black alpha 0.17 to transparent at 60% |
| 4 | Fold lighting | Fold map tiled at 700 dp, SOFT_LIGHT, per-instance offset |
| 5 | Warp streaks | 256x128 tile shown at 366*w*z by 183*w*z dp, SOFT_LIGHT |
| 6 | Weave | Tile at 366*w*z dp, OVERLAY, alpha = texture intensity (0.9 default; x1.25 in dark mode) |
| 7 | Thread gaps | Same tile, colour matrix scale 1.98 translate -0.09, MULTIPLY, alpha 0.24*t |
| 8 | Edge lines | 1 dp top highlight (white 0.38), 1 dp bottom line (black 0.14) |
| 9 | Stitches | below |
| 10 | Widget alpha | Applied by host or baked in |

w = weave scale (default 0.7, range 0.4 to 1.4); z = global fabric zoom (0.5 to 2.4, default 1); t = texture intensity. Per-instance offset is a stable hash of the instance id (0 to 420 dp), same for layers 4 to 7. Everything is clipped to the patch path (rounded rect, pill, circle, arch).

**Stitches**
- Running (Linen default): thickness 3.4 (2.4 small), length 12 (8), gap 7.2 (4.8), inset 8 (6), one row, hand variation +/-10% length, 0.14 spacing, 0.5 dp sideways wobble.
- Topstitch (Denim default): thickness 2.2 (1.7), length 6.2 (4.6), gap 1.8 (1.4), inset 7 (5); two rows 4.6 (3.4) apart when the shorter side is 56 dp or more.
- Blanket: edge thread plus inward stitches.
- "Small" = shorter side under 90 dp.
- Walk the outline clockwise with the `rrAt` path function and deterministic `rnd(i)` hash from 02 §4.5, so native output matches the prototype.
- Per stitch order: cast shadow, end holes with pale crescent, thread body, ply twist at 62 degrees (Running and Blanket only), cylinder shading, end darkening, four fibre hairlines.
- Light direction (-0.45, -0.89); highlight flips to face the light.
- Glyph cache with lengths quantised to 0.5 dp; shadows drawn in one blurred pass.
- No stitching for ghost app icons, background opacity 0.3 or lower, or style None.
- Thread colour: Denim = accent. Linen = accent blended 30% toward text colour. User may choose from 8 swatches.

**Colour resolution.** Preset base/ink/accent for the appearance, then shade (+/-30% toward white or black), then user overrides, then secondary text defaulting to ink blended 30% toward base, then the contrast guard (`ensureContrast` moves lightness only; user-chosen colours are respected with a non-blocking hint). A unit test over every preset x appearance fails the build if the guard cannot reach 5.0 / 4.7 / 3.2. A golden test measures contrast on baked pixels.

**Fallback.** Solid base colour with a one-line hem when a bake is missing, then retry. Never show a blank widget. Bake budget: 100 ms or less for a 4x2 running-stitch widget (validate in spike S2/S6).

**Design principles (kept from older SDD).** Subtle zoomed-out texture, legibility first, restrained texture behind small text, crisp icons, no strong fabric overlay on photographs, texture intensity may differ per family.

---

## 7. Texture and wallpaper sourcing

Prototype textures and wallpapers derive from third-party photos and are NOT releasable. Pinterest images are copyrighted: use them as look references only, never as source files. Ranked sources:

1. **Own photography (preferred).** Flat linen and denim in even daylight, phone on tripod: 10 linen colours, raw and washed denim.
2. **CC0 libraries as fallback** (e.g. Poly Haven, ambientCG). Confirm the licence on each asset page and record it. Run through the same normalisation.
3. **Procedural denim**: 75-ridge twill with yarn irregularity, 8% pale speckles (raw), mottling amplitude 0.12 (wash), as already specified.

Processing (02 §9): crop centre, measure thread spacing, resample to about 14 px at 1024, make seamless with a 28 px edge blend, subtract a 26 px blur, normalise amplitude to 0.15 (0.17 for Ivory and Pearl). Ship 1024x1024 grayscale lossless WebP.

Wallpapers: made from your own fabric photos; soft-focus, mid-tone for Light and deep for Dark, about 720x1560 WebP with vignette baked in; 8 to 12 bundled. Wallpaper logic stays separate from the fabric renderer (crop, blur, brightness, saturation, vignette).

**Licence ledger** (one row per asset: source, author, licence, proof) is required before any release. An in-app Licences screen lists third-party notices. Release blocker R5 stays open until the ledger exists.

---

## 8. Data design

### 8.1 Room tables

| Table | Columns | Notes |
|---|---|---|
| `widget_instance` | instanceId PK, appWidgetId unique, definitionId, providerKey, sizeClass, status, createdAt, updatedAt | index on appWidgetId, definitionId |
| `widget_config` | instanceId PK/FK, schemaVersion, fabricJson, configJson, updatedAt | one row per instance |
| `pending_placement` | id PK, providerKey, definitionId, fabricJson, configJson, createdAt, expiresAt | purged after expiry |
| `instance_file` | id PK, instanceId FK, kind, path, bytes | deleted with instance |
| `user_preset` | id PK, name, material, fabricJson, createdAt | Pro |
| `favorite` | id PK, type (widget/wallpaper/quote), targetId, createdAt | unique (type, targetId) |
| `weather_snapshot` | locationKey PK, json, fetchedAt, ttlSeconds | widgets read only this |
| `note`, `task`, `counter`, `countdown` | per 01 v1.0 §7.2 | Tier 2 |

Candidates from the older SDD that exist only if their widget family ships in a later wave: `AlarmConfiguration`, `WorldClock`, `Folder`, `FolderItem`, `PhotoWidget` (persisted URI + crop data). Do not create them earlier.

All JSON payloads carry `schemaVersion`. A `ConfigMigrator` upgrades at read time; unknown keys are ignored; invalid values are clamped. Room migrations are explicit; no destructive reset. Create instance + config in one transaction; save config before triggering a refresh.

```mermaid
erDiagram
  WIDGET_INSTANCE ||--|| WIDGET_CONFIG : has
  WIDGET_INSTANCE ||--o{ INSTANCE_FILE : owns
  WIDGET_INSTANCE {
    long instanceId PK
    int appWidgetId
    string definitionId
    string providerKey
  }
  WIDGET_CONFIG {
    long instanceId PK
    int schemaVersion
    string fabricJson
    string configJson
  }
  PENDING_PLACEMENT { long id PK string providerKey string definitionId long expiresAt }
  USER_PRESET { long id PK string name string material }
  FAVORITE { long id PK string type string targetId }
  WEATHER_SNAPSHOT { string locationKey PK string json long fetchedAt }
```

### 8.2 DataStore keys
`material` (LINEN), `appearance` (SYSTEM), `fabricZoom` (1.0), wallpaper id and adjustments (blur 7, brightness 100, saturation 100, dimming 0, vignette 30, crop 50/50), `weatherUnit` (C), `defaultWeatherLocation`, `installId` (UUID), `entitlement`, `onboardingDone`.

### 8.3 Backup
Back up Room and DataStore except entitlement cache and baked caches. Remap `appWidgetId` on restore.

---

## 9. Update strategy

| Widget | Trigger |
|---|---|
| Analog/digital clock | System-driven (`AnalogClock`, `TextClock`) |
| Calendar/date | WorkManager scheduled for midnight, plus date and time-zone change events |
| Battery | Power events, 15-minute periodic worker, sticky intent read at render |
| Weather | 30 to 60 minute periodic worker with network constraint and backoff; expedited refresh on tap |
| App shortcut / search | User action |
| Notes/tasks (Tier 2) | User action and DB observation |
| Quotes (Tier 2) | Daily, on date change |

Rules: no foreground service for freshness; share weather requests across instances; avoid duplicate workers; cancel work when no instance remains; periodic WorkManager is inexact and not a timer; show "updated at" when data is stale.

---

## 10. Permissions and capabilities

Request only when a feature is invoked, explain first, recheck on resume, keep unrelated features usable.

| Feature | Capability | Fallback |
|---|---|---|
| Weather by device location | `ACCESS_COARSE_LOCATION` (foreground only) | Manual city entry |
| Weather by city | none | n/a |
| Calendar widgets (agenda) | `READ_CALENDAR`, only if shipped | Non-agenda calendar widgets |
| Notifications | `POST_NOTIFICATIONS` only if the app posts any | Not requested in v1 |
| Network | `INTERNET`, `ACCESS_NETWORK_STATE` | Cached data |
| Photos (later wave) | System Photo Picker, persisted URI | Placeholder + reselect |
| Bluetooth, media session, steps, contacts, sensors | Deferred to later waves; requirements to be written per feature | Not in v0.9 or v1.0 |

Do not use `QUERY_ALL_PACKAGES`; use launcher-intent `<queries>`. No background location. Notification-listener and usage-access widgets are deferred. `WRITE_SECURE_SETTINGS` is not used; system toggles open settings panels.

---

## 11. Backend (Spring Boot, per 05)

- `GET /api/v1/weather?lat&lon` or `?q`. Coordinates rounded to 1 decimal (about 11 km). Fresh TTL 20 min **[Proposal]**, stale-on-error up to 3 hours, single-flight per key. Returns both `usEpaIndex` and `pm25`; air-quality bands come from the index only.
- Rate limits **[Proposal]**: 30 requests/hour per install, 300/hour per IP.
- One error shape: `error.code`, message, `retryAfterSeconds`.
- `POST /api/v1/billing/verify`; optional `GET /api/v1/billing/status`.
- Single table `purchase_verification` as defined in 05 §6.
- Never log precise coordinates. Secrets in a secret manager, never in the APK. Entitlement token: ES256, private key server-only, public keys embedded in the app by `kid`.
- Weather provider selection, base URL, quota and attribution terms: to be documented per the SDD §10.6 API checklist (provider, auth, schema, errors, timeout, retry, rate limit, cache, terms, privacy) before implementation. Hosting platform: not yet decided.

---

## 12. Billing flow

Unacknowledged purchases are refunded by Google automatically after 3 days **[Verify current window]**. 05 had the server acknowledge; a backend outage at purchase time could cost the purchase.

1. App launches the billing flow and receives the purchase.
2. **Client acknowledges immediately** and unlocks Pro locally (Play Billing is the on-device source of truth, works offline).
3. When online, app calls `/billing/verify`. Server validates, dedupes by SHA-256 of the token, acknowledges if still needed (idempotent), returns the signed entitlement.
4. Signed token is a backup that survives Play cache gaps. Re-verify at most daily.
5. On refund/void, downgrade Pro features but keep all user settings.

All gating goes through `EntitlementPolicy`.

---

## 13. Capability tiers (honest behaviour)

- Toggles (Wi-Fi, Bluetooth, etc.) open the relevant settings panel; no fake switches.
- Compass: launch tile, not a live sensor widget, in v1.
- Clipboard history: "Saved clips" (user-saved, not system history).
- Music, earbuds, steps, contacts, sensors: later waves; each needs a feature spec with permission matrix before work starts.

---

## 14. Errors and fallbacks

| Failure | Behaviour |
|---|---|
| Weather provider down / timeout | Show cached snapshot with "updated at"; retry with backoff |
| Rate limit | Use cache; surface `retryAfterSeconds` |
| Invalid location | Prompt to re-enter city |
| Location denied | Offer manual city |
| No network, no cache | "Weather unavailable" state, tap to retry |
| Bake missing | Solid base + hem, then retry |
| Invalid configuration | Block save, explain setting; clamp on read |
| Migration failure | Recover safely; never silently erase data |
| Widget removed | Remove mapping, files, cached bitmaps, cancel work |
| Billing unreachable | Local Play Billing state still grants Pro; verify later |
| Pending placement expired | Quick-pick flow in `ConfigureActivity` |

Retry only transient failures; exponential backoff; no retry storms. Logs are structured and contain no tokens or coordinates.

---

## 15. Security and privacy

- HTTPS only; cleartext forbidden. R8 enabled with keep rules for Glance and serialization.
- No provider key in the APK; backend proxy holds it.
- App-private storage; no personal data in logs.
- Privacy policy must state: manual city goes to your backend and the weather provider; approximate coordinates (rounded) go to your backend only if the user chooses "Use my location"; what is cached and for how long; how to clear it; purchase tokens are processed by the backend for verification.
- Data safety form must match the actual code (see §17).

---

## 16. Testing

Layers: unit (resolver, contrast guard, ConfigMigrator, EntitlementPolicy), database (DAOs, transactions, migrations), API (serialization, errors, timeouts, cache), widget (add, update, resize, remove, restore), golden (native bake vs prototype exports), permission (grant, deny, revoke, return from settings), compatibility (launchers, sizes), accessibility (contrast, font scale, touch targets), performance (cold start under 2.0 s, bake time, memory), security (secrets, storage, network).

Essential scenarios: first install; Linen Light; add a clock; change shade and texture; second clock with different config; Linen Dark; Denim Light and Dark; resize; restart app and device; persistence; deny location then enter city; offline weather; remove widgets and verify cleanup; billing purchase, restore, reinstall; small and large screens; edge-to-edge and predictive back (API 36); database upgrade; battery saver and aggressive OEM background limits.

Release gate: golden tests pass; contrast guard passes for every shipped preset; permission flows tested; billing verified with Play test accounts; launcher matrix of at least Pixel, Samsung and one aggressive-battery OEM; crash-free sessions 99.5% or higher in closed testing.

---

## 17. Google Play release requirements

Items I cannot verify from the files are marked.

1. Developer account: individual account requested, not yet approved. New personal accounts may require a closed test with a minimum tester count and duration before production access **[Verify exact numbers in Play Console]**. Recruit testers early; an organisation account is an alternative if you have a legal entity.
2. Accurate store listing with real native screenshots (not prototype mock-ups); no bundled brand logos.
3. Privacy policy URL, content rating, ads declaration (none), in-app product declaration (one-time Pro).
4. Data safety: declare weather location handling exactly as built (manual city only vs coarse location sent to your backend).
5. Permissions: only those in §10.
6. App bundle (AAB), signing configured, versionCode/versionName managed.
7. Stability: Play's technical quality thresholds (crash rate, wake lock) apply **[Verify current thresholds]**.
8. Licence ledger complete (R5).
9. In-app Licences screen.

---

## 18. Versions and effort (no dates)

Team: 3 developers, working all days. Estimates are developer-days of planned work, not calendar days. Re-estimate after v0.5 from measured velocity.

| Version | Content | Effort (dev-days) |
|---|---|---|
| v0.1 Spikes | S1 to S7 (§19) | 6 |
| v0.5 Vertical slice | Fabric Engine; one clock widget pinned on a real launcher; weather endpoint working in staging | 18 |
| v0.9 Closed-test build | 12 definitions, app screens, paywall, billing sandbox, backend in production | 28 |
| v1.0 | Remaining 10 of the 22 core definitions, polish, Play forms, store listing | 14 |
| v1.0.1 | The 12 stretch definitions (Tier 2) plus bundled wallpapers | 10 |
| Later waves | Remaining 155 definitions of the 189 | Re-estimate after v1.0 |

Wave split of the 155: the earlier figures I quoted (87 and 62) sum to 149, not 155. Reconcile against 03 §6.2 before planning waves.

**v0.9 definitions (12):** `clock-an0`, `clock-an1`, `clock-dg0`, `clock-dg1`, `clock-ov0`, `cal-cal1`, `cal-cal5`, `bat-bat0`, `bat-bat1`, `wx-wx0`, `wx-wx2`, `app_shortcut`.
**Added in v1.0 (10):** `clock-an4`, `clock-dg2`, `clock-dg5`, `clock-dg6`, `clock-dy0`, `cal-cal7`, `bat-bat4`, `bat-bat6`, `wx-wx3`, `wx-wx4`.
The 12 stretch definitions for v1.0.1 are listed in 06 (not visible to me; copy from there).

Public release depends on Play account approval and any required closed-test period, not on development effort alone.

---

## 19. Spikes (run first)

| ID | Question | Fallback |
|---|---|---|
| S1 | `AnalogClock` hands styled to the fabric? | Pre-built hand colourways |
| S2 | Baked bitmap as widget background: 6 widgets without transaction errors or lag? | Smaller bakes, size buckets |
| S3 | Bundled fonts in `TextClock`? | System font for live text |
| S4 | Pin flow plus pending binding on 3 launchers | Quick-pick on every placement |
| S5 | Billing sandbox: purchase, restore, reinstall | Client-only check first |
| S6 | Native render matches prototype exports for 3 presets x 3 stitches | Simplify twist and fibre layers |
| S7 | WorkManager staleness on aggressive OEM | "Updated at" label |
| S8 (new) | API 36: edge-to-edge insets and predictive back in `ConfigureActivity` and app screens | Fix per Android 16 guidance |

---

## 20. Open items

1. Confirm minSdk 31 with compile/targetSdk 36 (§3), not minSdk 36.
2. Package name `com.loomwidgets.app` and app name "Loom Widgets": check Play and trademark availability; both are temporary until you confirm.
3. Backend hosting platform and weather provider: not decided.
4. Attach 02 to 06 and the prototype HTML so I can apply the §21 change list exactly and diff §6 constants.
5. Real Play closed-test requirement for your account type **[Verify]**.
6. Reconcile the 155 remaining definitions into waves (03 §6.2).
7. Source of the 12 stretch definitions (06).

---

## Appendix A. Reference diagrams

```mermaid
flowchart TB
  U[User] --> APP[Compose App]
  APP --> VM[ViewModels / Use cases]
  VM --> REPO[Repositories]
  REPO --> ROOM[(Room)]
  REPO --> DS[(DataStore)]
  REPO --> NET[Retrofit client]
  NET --> BE[Spring Boot backend]
  BE --> WX[Weather provider]
  BE --> PLAY[Google Play Developer API]
  VM --> FE[Fabric Engine]
  FE --> CACHE[(Bitmap cache)]
  FE --> WID[Widget renderers]
  WID --> LAUNCHER[Android Launcher]
  WM[WorkManager] --> REPO
  WM --> WID
```

```mermaid
sequenceDiagram
  actor User
  participant App
  participant Play as Play Billing
  participant BE as Backend
  User->>App: Tap Unlock Pro
  App->>Play: Launch billing flow
  Play-->>App: Purchase
  App->>Play: Acknowledge (client)
  App->>App: Unlock Pro locally
  App->>BE: POST /billing/verify (when online)
  BE->>Play: Verify, acknowledge if needed
  BE-->>App: Signed entitlement
```

## Appendix B. Kept from the older SDD, still valid
Registry-based expansion (new widget = definition + config model + renderer + data source + permission declaration + update policy + tests + assets); config schema versioning; "design around reusable capabilities, not the number of variants"; build one complete widget end-to-end before expanding; each widget's acceptance criteria cover discoverability, preview accuracy, valid config, persistence, correct launcher rendering, data freshness, permission-denied and offline behaviour, resize, removal and accessibility.

Dropped from the older SDD for v1: about 40 modules, optional backend, builder, wallpaper remote API, accounts, cloud sync, Bluetooth/media/sensor/contacts/steps integrations (moved to later waves), RemoteViews-vs-Glance "undecided" (decided: Glance plus AndroidRemoteViews).
