# 06 — Delivery Plan (v2, rebuilt from 01 v1.2)

No dates and no deadline. Versions and effort only. Team: 3 developers, working all days. The old 60/70/73-day figures are discarded. Effort is developer-days of planned work, not calendar days; re-estimate after v0.5 from measured velocity.

## 1. Versions

| Version | Content | Effort |
|---|---|---|
| v0.1 | Spikes S1 to S8 | 6 |
| v0.5 | Vertical slice: Fabric Engine, one clock widget pinned on a real launcher, weather endpoint in staging | 18 |
| v0.9 | 12 definitions, app screens, paywall, billing sandbox, backend in production, closed-test build | 28 |
| v1.0 | Remaining 10 core definitions, polish, Play forms, store listing | 14 |
| v1.0.1 | 12 stretch definitions, bundled wallpapers, Tier 2 DB migration 1 to 2 | 10 |
| Later | 155 definitions; re-estimate after v1.0 | n/a |

Public release also depends on Play account approval and any required closed-test period, not only on development.

## 2. Spikes (run first)

| ID | Question | Fallback |
|---|---|---|
| S1 | `AnalogClock` hands styled to the fabric? | Pre-built hand colourways |
| S2 | Baked bitmap as widget background, 6 widgets, no transaction errors or lag? | Smaller bakes, size buckets |
| S3 | Bundled fonts in `TextClock`? | System font for live text |
| S4 | Pin flow plus pending binding on 3 launchers | Quick-pick every time |
| S5 | Billing sandbox: purchase, restore, reinstall | Client-only check first |
| S6 | Native render matches prototype exports (3 presets x 3 stitches) | Simplify twist and fibre layers |
| S7 | WorkManager staleness on an aggressive OEM | "Updated at" label |
| S8 | API 36 edge-to-edge and predictive back in app and ConfigureActivity | Follow Android 16 guidance |

## 3. Work breakdown by version

**v0.1:** project setup (7 modules, Hilt, Room schema export, CI build), spikes, backend skeleton.
**v0.5:** Fabric Engine (layers 0 to 10), contrast guard and tests, tile pipeline, `FabricDatabase` and `WidgetRepository` (DATABASE_DESIGN), pin flow and ConfigureActivity, one clock widget, weather endpoint and cache.
**v0.9:** remaining 11 definitions, Home/Explore/Detail/Favourites/Settings/Paywall/Licences, EntitlementPolicy, billing client + `/billing/verify`, update coordination (workers), golden tests, licence ledger started, closed-test build.
**v1.0:** the 10 added definitions, accessibility pass, launcher matrix, data safety and privacy policy, store assets with real screenshots.
**v1.0.1:** 12 stretch definitions **[Source needed: names]**, Tier 2 tables, wallpapers.

## 4. Ownership
Dev A (3 years Android): `core-fabric`, widget rendering, Glance/RemoteViews reviews. Devs B and C (Java/Spring Boot): backend first, then `core-data`, `core-network`, workers, billing. Compose screens shared. Claude Code writes boilerplate (DTOs, DAOs, registry tests, golden harness); humans review engine maths and billing line by line.

## 5. Definition of done (every widget)
Catalogue entry; config schema + validator; preview and launcher output match; persistence across process death and reboot; resize; removal cleanup; offline/permission-denied states; contrast guard passes; accessibility labels; tests green.

## 6. Release gates
Golden tests; contrast guard for all shipped presets; permission flows; billing with Play test accounts; launcher matrix (Pixel, Samsung, one aggressive-battery OEM); crash-free sessions 99.5% or higher in closed testing; licence ledger complete; Data safety matches code.

## 7. Risks
R5 licence ledger and asset provenance (blocker). Glance inexperience (mitigate with S1 to S4, Dev A review). Play account approval and closed-test requirement **[Verify]**. Bake performance on low-end devices (S2, S6). OEM background limits (S7). API 36 behaviour changes (S8).
