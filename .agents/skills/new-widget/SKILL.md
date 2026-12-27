---
name: new-widget
description: Add one widget definition to Fabric Widgets end to end (registry JSON, config model and validator, renderer, data source, provider, tests, feature doc). Use when asked to implement a widget such as clock-an1 or wx-wx0.
---

# New widget

Sources: `docs/knowledge/03_WIDGET_CATALOGUE.md`, `01_FINAL_SYSTEM_DESIGN.md` §5, §9, §10, Appendix B, `06_DELIVERY_PLAN.md` §5, `02_FABRIC_ENGINE_SPEC.md`.

## Before writing code
1. Confirm the definition id is in the plan for the current version (`PLAN_0x`). If it is not, stop and ask.
2. Collect from the docs: family, supported sizes, data source, update policy, capabilities, tier, wave, default accent. Anything the docs mark **[Source needed]** (names, sizes, accents): ask; do not invent it.
3. If it needs a permission outside `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_COARSE_LOCATION`: stop and ask.
4. If the family does not exist yet, a feature spec is needed first (data source, permissions, update policy, error states).
5. Present the plan (files to add or change) and wait for approval.

## Build (smallest version that meets the definition)
1. Registry entry in the bundled definitions JSON (format: 03 §3). The `id` is permanent. Set `wave` so unfinished widgets stay out of release builds.
2. Family config model plus validator that clamps ranges; JSON carries `schemaVersion`.
3. Renderer in `widgets/<family>`: background from the Fabric Engine (the only code that draws cloth), dynamic text as native widget text, `TextClock`/`AnalogClock` for live time, no seconds, no sliders.
4. Data source behind an adapter interface, if needed. Widgets read cached snapshots only.
5. Provider/receiver for the family × size class with `SizeMode.Exact`. Reuse the existing one if present.
6. Update policy wired (`system_driven`, `midnight_worker`, `power_events`, `weather_worker`, `user_action`). No foreground service; no duplicate workers.
7. States: bake fallback (solid base plus hem, never blank), offline, permission denied, stale "updated at".
8. Accessibility: content descriptions (including baked numerals), contrast guard passes, 48 dp targets.
9. Logging per `docs/logging.md`: every function logs entry (`v`/`d`); bake fallback, stale data and worker retry log `w`; failures log `e` with the exception; no coordinates, city or tokens.

## Tests (definition of done, 06 §5)
Registry test; validator and clamp tests; golden bake for Linen/Denim × Light/Dark at each supported size (`WidgetGoldenTest` in `:widgets` picks up every registry definition: give it fixed inputs if the face reads live data, update its definition count, then record the 4 new references with `-Pgolden.record` and look at them); `WidgetMatrixTest` covers provider XML, resize, process death, removal and restore once the provider is in `WidgetProviders.ALL` (raise its provider and definition counts); contrast guard; persistence across process death; resize; removal cleanup; offline and permission-denied states.

## After
- Create or update `docs/features/<family>.md`, then generate or refresh the `feature-<family>` skill from it (format in `AGENTS.md`, "Feature docs and feature skills"). Update `docs/project_status.md` (and `docs/Architecture.md` if the structure changed).
- New texture, font or icon asset: add a licence-ledger row in the same commit.
- Commit with `/commit` on a `feature/<issue#>-<slug>` branch.
