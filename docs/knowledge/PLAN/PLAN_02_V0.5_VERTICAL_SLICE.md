# v0.5 — Vertical Slice (18 dev-days)

## Goal
One complete path from fabric to launcher: a real `clock-an0` widget with real Linen and Denim cloth, placed through the real pin flow, stored in the real database, plus the weather endpoint working in staging. This validates the architecture before building the catalogue.

## In scope
| ID | Task | Owner | Days |
|---|---|---|---|
| E1 | Fabric Engine core: layers 0 to 10 (01 §6), shape clipping, per-instance offset | Dev A | 4 |
| E2 | Colour resolution and contrast guard, plus the unit test over every preset x appearance | Dev A | 2 |
| E3 | Tile pipeline: load weave/streak/fold tiles; starter assets from your own photography or CC0 (ledger rows added) | Dev A, Dev C | 2 |
| E4 | Golden test harness: bake to PNG and compare against prototype exports | Dev C | 1 |
| D1 | Room v1 schema, DAOs, database, repository, ConfigMigrator (DATABASE_DESIGN) plus DAO tests | Dev B | 2 |
| P1 | Pin flow: `pending_placement`, `requestPinAppWidget`, ConfigureActivity (claim path and quick-pick path), onDeleted/onRestored | Dev A, Dev B | 3 |
| W1 | `clock-an0` widget: baked dial, `AnalogClock` hands, Glance/RemoteViews provider, bitmap cache, fallback hem | Dev A | 2 |
| B1 | Backend weather endpoint `GET /api/v1/weather` with in-memory cache, single-flight, stale-on-error, error shape, rate limit; deployed to staging | Dev B, Dev C | 2 |

## Minimal UI for the slice
A single debug screen: pick Linen/Denim, Light/Dark, a preset, a stitch style; live preview; "Add to home screen". Real screens come in v0.9.

## Out of scope
Catalogue, favourites, settings, paywall, billing, other widgets, wallpapers.

## Test plan
- Unit: resolver, contrast guard (all presets), ConfigMigrator.
- Database: unique appWidgetId; cascade delete; `createFromPending` idempotent; expired pending ignored; remap on restore.
- Golden: 3 presets x 3 stitch styles vs prototype.
- Widget manual: place two instances of `clock-an0` with different fabrics; resize; rotate; restart app and phone; remove one and confirm cleanup; place from system picker (quick-pick path).
- Backend: cache hit, stale-on-error, concurrent identical requests produce one upstream call, invalid location, rate limit.
- Performance: measure bake time for a 4x2 widget on a mid-range device; budget 100 ms or less.

## Exit criteria
1. `clock-an0` shows correct time and fabric on Pixel, Samsung and one aggressive-battery OEM launcher.
2. Two instances keep independent configs after phone restart.
3. Golden tests pass; contrast guard test passes for all presets.
4. Bake time within budget or a documented fix.
5. Weather endpoint answers from staging with cache behaviour proven.
6. Re-estimate v0.9 and v1.0 effort from measured velocity and update this plan.
