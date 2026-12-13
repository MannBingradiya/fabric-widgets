# v0.1 — Foundation and Risk Removal (6 dev-days)

## Goal
A project that builds and runs on API 36, with the risky unknowns answered by spikes before any real feature work. No user-visible features.

## In scope
| ID | Task | Owner | Days |
|---|---|---|---|
| F1 | Create Android project: package `com.loomwidgets.app` (temporary), 7 modules (app, core-fabric, core-data, core-network, core-design, feature, widgets), compileSdk/targetSdk 36, minSdk 31, Hilt, Compose, Room (schema export on), kotlinx.serialization, WorkManager | Dev A | 1 |
| F2 | CI: build, unit tests, lint on every push; signing config placeholder; version catalog | Dev B | 0.5 |
| F3 | Backend skeleton: Spring Boot project, health endpoint, error shape, Flyway wired, config per environment | Dev B, Dev C | 1 |
| F4 | Spikes S1 to S8 (below) | Dev A leads, all join | 3.5 |

## Spikes
| ID | Question | Pass condition | Fallback |
|---|---|---|---|
| S1 | `AnalogClock` hands styled to fabric | Hands readable on a baked dial in both appearances | Pre-built hand colourways |
| S2 | Baked bitmap as widget background | 6 widgets update with no transaction-size error or visible lag | Smaller bakes, size buckets |
| S3 | Bundled fonts in `TextClock` | Chosen font renders | System font for live text |
| S4 | Pin flow plus pending binding | Works on 3 launchers | Quick-pick every placement |
| S5 | Billing sandbox | Purchase, acknowledge, restore, reinstall all work with a test account | Client-only check first |
| S6 | Native render vs prototype exports | 3 presets x 3 stitch styles visually match | Simplify twist and fibre layers |
| S7 | WorkManager staleness on aggressive OEM | Weather refresh behaviour measured | "Updated at" label |
| S8 | API 36 edge-to-edge and predictive back | Sample screen and a stub ConfigureActivity behave correctly | Follow Android 16 guidance |

S5 and S7 depend on Play account approval and a physical OEM device; if blocked, record it and carry the spike into v0.5.

## Out of scope
Any real widget, any real screen, billing UI, wallpaper, Tier 2.

## Decisions to close in this version
Weather provider; backend hosting; raw-token storage choice; confirm package and app name availability.

## Test plan
Build and lint pass in CI. Each spike has a written result (pass, fail, fallback chosen) in a short spike log file. Room schema file v1 exported and committed.

## Exit criteria
1. CI green on a clean checkout.
2. All 8 spikes have a recorded result; any failed spike has its fallback chosen.
3. Provider and hosting decided.
4. Photography and licence ledger started; Play account application in progress.
