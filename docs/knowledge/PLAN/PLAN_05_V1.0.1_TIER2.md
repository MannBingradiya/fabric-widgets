# v1.0.1 — Tier 2 (10 dev-days)

## Goal
Add the 12 stretch definitions (total 34) and bundled wallpapers, using the proven families and the first real schema migration.

## Definitions
12 stretch definitions **[Source needed: names from the original 03/06; I cannot list them without inventing]**. Whatever they are, each must fit an existing family or have a written feature spec (data source, permissions, update policy, error states) before work starts.

## In scope
| ID | Task | Owner | Days |
|---|---|---|---|
| W4 | The 12 definitions: JSON, config validators, renderers, tests | Dev A, Dev B | 6 |
| D2 | Room migration 1 to 2: Tier 2 tables if the chosen definitions need them (note, task, counter, countdown **[column list to confirm]**), migration test with real v1 data | Dev B | 1.5 |
| WP1 | Bundled wallpapers: 8 to 12 from your own fabric photos, soft-focus, light/dark, WebP; wallpaper screen with crop, blur, brightness, saturation, dimming, vignette (DataStore keys already defined) | Dev C | 1.5 |
| T2 | Regression, ledger update for new assets, release | all | 1 |

## Out of scope
Remote wallpaper service, accounts, Bluetooth/media/sensor/contacts.

## Test plan
Migration 1 to 2 from a database with placed widgets (config survives); new widgets across the Linen/Denim x Light/Dark matrix; wallpaper apply, crop, missing-file recovery; full v1.0 regression; upgrade from v1.0.

## Exit criteria
1. Migration proven on real v1.0 data.
2. 34 definitions pass the matrix.
3. Wallpaper assets in the licence ledger.
4. No regression in v1.0 behaviour.
