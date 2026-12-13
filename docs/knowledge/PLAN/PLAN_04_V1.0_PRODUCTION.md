# v1.0 — Production Release, 22 Core Definitions (14 dev-days)

## Goal
Finish the core catalogue, fix what testers found, and meet every Play requirement for a production release.

## Definitions added (10, total 22)
`clock-an4`, `clock-dg2`, `clock-dg5`, `clock-dg6`, `clock-dy0`, `cal-cal7`, `bat-bat4`, `bat-bat6`, `wx-wx3`, `wx-wx4`.

## In scope
| ID | Task | Owner | Days |
|---|---|---|---|
| W3 | The 10 definitions (reuse existing families; mostly registry JSON, renderer variants, tests) | Dev A, Dev B | 5 |
| X1 | Fixes from closed-test feedback and crash reports | all | 2 |
| X2 | Accessibility pass (labels, contrast hints, font scale, reduced motion) | Dev C | 1.5 |
| X3 | Launcher and device matrix testing on additional devices/OEMs | Dev C | 2 |
| X4 | Privacy policy published; Data safety form matched to the code; content rating; ads declaration (none); in-app product declaration; store listing with real native screenshots | Dev B | 2.5 |
| X5 | Licence ledger completed and Licences screen verified; final asset check | Dev A | 1 |

## Out of scope
New capability families, wallpapers, Tier 2.

## Play checklist
Individual account approved; closed-test requirement for the account type met **[Verify numbers]**; AAB signed; targetSdk 36; permissions limited to those in 01 §10; no `QUERY_ALL_PACKAGES`; no brand logos in assets; Data safety matches whether the app sends only a city name or also rounded coarse location; privacy policy URL live; technical quality thresholds checked **[Verify current thresholds]**.

## Test plan
Full regression of v0.9 matrix extended to 22 definitions; upgrade test from the v0.9 build to v1.0 (Room migration test even if schema is unchanged, widgets keep config); clean install test; billing re-test including restore; Play pre-launch report reviewed; accessibility scan; performance recheck.

## Exit criteria
1. All 22 definitions pass the matrix.
2. Upgrade from v0.9 preserves widgets and Pro.
3. Data safety, privacy policy and listing reviewed against code.
4. No open blocker (R5 closed).
5. Release candidate submitted to production track.
