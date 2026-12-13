# Fabric Widgets — Version-wise Development Plan (Overview)

Based on 01_FINAL_SYSTEM_DESIGN.md v1.2 (authoritative), DATABASE_DESIGN.md and 06_DELIVERY_PLAN.md. No dates and no deadline. Effort is in developer-days of planned work (3 developers, all days). Re-estimate after v0.5 from measured velocity.

## How the plan works
Each version adds one layer and must pass its own test gate before the next starts. Version N+1 never starts by fixing leftover defects from N: the exit criteria of N are the entry criteria of N+1.

| Version | Theme | Builds on | What the user can do at the end | Effort |
|---|---|---|---|---|
| v0.1 | Foundation and risk removal | nothing | Nothing visible; risks answered, project builds | 6 |
| v0.5 | Vertical slice | v0.1 | One real clock widget on a real launcher, with real fabric | 18 |
| v0.9 | Closed-test build (core product) | v0.5 | Browse, customise, place 12 widget definitions; Free and Pro | 28 |
| v1.0 | Production release (22 core) | v0.9 | Full core product, store-ready | 14 |
| v1.0.1 | Tier 2 | v1.0 | 12 more definitions, wallpapers | 10 |
| v1.1 onward | Capability waves | v1.0.1 | 155 remaining definitions in capability groups | re-estimate after v1.0 |

Files: PLAN_01_V0.1_FOUNDATION.md, PLAN_02_V0.5_VERTICAL_SLICE.md, PLAN_03_V0.9_CORE_BUILD.md, PLAN_04_V1.0_PRODUCTION.md, PLAN_05_V1.0.1_TIER2.md, PLAN_06_V1.1_PLUS_WAVES.md.

## Principles
1. **Simple first.** v0.9 and v1.0 use only local data plus weather. No Bluetooth, media, sensors, contacts or steps before v1.1.
2. **One path, proven.** Build one widget end to end (v0.5) before building twelve.
3. **Every feature ships with its tests.** A task is done only when its tests in the version's test plan pass.
4. **Honest behaviour.** No fake toggles or fake data; unsupported things open settings or show unavailable.
5. **Gates, not hopes.** Contrast guard, golden tests, permission flows and billing tests are release gates from v0.9.

## Cross-version tracks (run in parallel, started early)
| Track | Starts | Why early |
|---|---|---|
| Texture and wallpaper photography, licence ledger | v0.1 | Asset provenance is a release blocker (R5); photography takes real time |
| Play Console account approval, tester recruitment | v0.1 | Approval and any closed-test requirement are outside development control **[Verify requirement]** |
| Weather provider choice and backend hosting choice | v0.1 | Needed by v0.5 |
| Privacy policy draft | v0.5 | Must match the code before v0.9 closed test |

## Standard test types used in every version
Unit, database (DAO and migration), widget (add, update, resize, remove, restore), golden (native bake vs prototype), permission (grant, deny, revoke, settings return), compatibility (launchers and screen sizes), accessibility, performance, security. Each version file says which apply.

## Open items affecting the plan
1. Original 03: names of the 12 stretch definitions and the wave split of the 155 remaining. Until supplied, v1.0.1 and v1.1+ are described by capability, not by definition id.
2. Weather provider and hosting not chosen.
3. Raw purchase token storage decision (DATABASE_DESIGN §7).
4. Play closed-test requirement for the account type **[Verify]**.
