# v0.9 — Core Product, Closed-Test Build (28 dev-days)

## Goal
The complete core experience with 12 definitions: browse, customise, place, Free and Pro, weather, update handling. This build goes to closed testers.

## Definitions (12)
`clock-an0` (done in v0.5), `clock-an1`, `clock-dg0`, `clock-dg1`, `clock-ov0`, `cal-cal1`, `cal-cal5`, `bat-bat0`, `bat-bat1`, `wx-wx0`, `wx-wx2`, `app_shortcut`.

## In scope
| ID | Task | Owner | Days |
|---|---|---|---|
| W2 | The other 11 definitions: registry JSON, family config models and validators, renderers (clock, calendar, battery, weather, app shortcut) | Dev A + Dev B | 8 |
| U1 | Screens: Home, Explore, Detail/Customise (live preview, all fabric controls), Favourites, Settings, Licences (04) | Dev A, Dev C | 7 |
| M1 | Monetisation: `EntitlementPolicy`, Paywall, Play Billing client with client-side acknowledgement, restore purchase | Dev B | 2.5 |
| M2 | Backend `/billing/verify` (+ optional status), `purchase_verification` Flyway V1, signed entitlement, deploy backend to production | Dev B, Dev C | 3.5 |
| K1 | Update coordination: midnight worker (calendar), power events plus 15-min worker (battery), weather worker with backoff, app-shortcut package queries; daily maintenance worker (purge expired pending, old weather, reconcile) | Dev C | 2 |
| T1 | Regression and golden coverage for all 12; permission tests | Dev C | 2 |
| R1 | Closed-test release: AAB signing, Play Console setup, internal then closed track, tester onboarding, crash reporting | Dev A | 3 |

(Task totals: 28. The wiring of weather location, including optional "Use my location" with rationale sheet, is inside U1/W2.)

## Out of scope
Wallpapers, user-created presets beyond the basic Pro save, Tier 2 definitions, any Bluetooth/media/sensor/contacts feature.

## Free and Pro
Free: Ivory, Oatmeal, Charcoal Linen, Indigo, Midnight Denim (all stitch styles). Pro (one-time): other presets and the other Pro gates in 01 §12.2 **[confirm list from the original files]**.

## Test plan
- Widget matrix: every definition x Linen/Denim x Light/Dark x supported sizes (bake correctness, contrast, resize).
- Permissions: location denied, permanently denied, granted; calendar not requested unless an agenda widget ships; return from settings.
- Weather: offline with cache, offline without cache, provider failure, invalid city, rate limit.
- Billing: purchase, pending purchase, cancel, refund, restore after reinstall, backend down at purchase time (client acknowledgement still unlocks Pro), duplicate verify.
- Lifecycle: process death, phone restart, widget removal cleanup, backup/restore remap.
- API 36: edge-to-edge and predictive back on every screen and ConfigureActivity; tablet/split-screen sizes.
- Accessibility: font scale 200%, TalkBack labels, 48 dp touch targets.
- Performance: cold start under 2.0 s; memory with 6 widgets placed.
- Security: no secrets in the APK; no coordinates or tokens in logs; HTTPS only.

## Exit criteria
1. All 12 definitions pass the widget matrix on the launcher set (Pixel, Samsung, one aggressive-battery OEM).
2. Billing verified with Play test accounts, including the backend-outage case.
3. Closed-test build installed by testers; crash-free sessions 99.5% or higher over the test period **[track against Play Console]**.
4. Contrast and golden gates green.
5. Licence ledger covers every shipped texture and font.
6. Tester feedback triaged into v1.0 tasks.
