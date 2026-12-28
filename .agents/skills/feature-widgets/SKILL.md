---
name: feature-widgets
description: How the launcher widgets in :widgets work (Glance providers, clock-an0 skeleton, baked-cloth render path, FabricChoice fabric JSON, delete/restore through WidgetLifecycleWorker, WidgetEntryPoint, the widget definition registry). Use when adding or changing a widget provider, a registry entry, its rendering, its stored fabric JSON or its remove/restore handling, or when a widgets test or coverage check fails.
---

# widgets (Glance)

Source of truth: `docs/features/widgets.md`. Read it before changing anything here.

## Key files
- `widgets/src/main/java/com/widgets/widgetsapp/widgets/clock/` — `ClockAnalog.kt` (ids), `ClockAnalogProvider.kt` (receiver), `ClockFace.kt`, `ClockBaker.kt`, `ClockGeometry.kt` (dial and hands); `preview/` (the Detail screen's live preview)
- `widgets/src/main/java/com/widgets/widgetsapp/widgets/ui/ClockAnalogWidget.kt` — Glance UI (no logic here; excluded from coverage)
- `render/WidgetState.kt`, `fabric/FabricChoice.kt`, `lifecycle/`, `di/WidgetsModule.kt`
- `registry/` and `widgets/src/main/assets/registry/definitions.json` — the bundled catalogue (03 §3, §4)
- `widgets/src/main/res/xml/clock_analog_info.xml`, `widgets/src/main/AndroidManifest.xml`

## Workflows
- Render: `WidgetState.of(id, repository.instance(id))`, then `state.spec(dp size, density, night)`. Show `renderer.placeholder(spec)`, then `renderer.bake(spec)` off the main thread. Draw anything on the cloth with `BakeResult.colors`, never the flat resolve.
- Clock: `ClockBaker.bake(ClockGeometry.sidePx(spec), dpi, ink, accent)` on `Dispatchers.Default`, then `setIcon` on the `AnalogClock` (`setDial`, `setHourHand`, `setMinuteHand`). Never add a second hand (01 §5).
- Preview: `PreviewRenderer.render(choice, frame, time)` bakes like the widget, then draws the clock; keep it in step with `ClockAnalogWidget` so the preview matches.
- New analog dial: add an `AnalogDial` value with the prototype numbers, map its id in `AnalogDial.forDefinition` and `ClockAnalog.DEFINITION_IDS`. Numerals use `ClockFonts.serif`.
- New digital face: add a `DigitalFace` value and its layout (copy `widget_clock_dg0.xml`, change the font), map its id in `DigitalFace.forDefinition` and `ClockDigital.DEFINITION_IDS`.
- New provider (new family or size): a receiver on `FabricWidgetReceiver`, its `appwidget-provider` xml, a manifest entry and a `ProviderSpec` in `WidgetProviders.ALL` (with its `PatchShape`, such as `PILL` for the oval clock); claim, quick-pick, redraw and restore then cover it.
- Widget with live data (not a `TextClock`): read it in `provideGlance`, pass it as `FabricCloth`'s `faceKey`, bake the face as a `PatchBitmap` with a content description, and redraw from a worker (see `battery/BatteryUpdates.kt`); manifest receivers for implicit system broadcasts such as power events are skipped once the app is idle.
- Per-widget options beyond the fabric (such as the app shortcut's app): a serializable options class with a validator, stored in `WidgetConfig.options`; pass it through `PinRequester.request` and `PinClaimer.saveChoice`; never log user-chosen values such as package names.
- New definition: add its entry to `definitions.json` and its provider in `WidgetProviders` (03 §3 fields; `id` is stable forever), then its provider, config model, renderer and tests. `WidgetDefinitionRegistryTest` reads the bundled file; extend it for the new entry. `WidgetGoldenTest` then fails until its 4 references (Linen/Denim × Light/Dark) are recorded with `-Pgolden.record` and its definition count is raised. `WidgetMatrixTest` checks the provider XML (70n − 30 dp minimum, target cells, no `updatePeriodMillis`) and needs its counts raised too.
- New provider:
  1. Add a receiver with a manifest entry and an info XML.
  2. Add its component to `WidgetLifecycleWorker.liveIds`.
  3. Update its widgets after a restore.
- Pin: `PinRequester.request(choice)` (from the app), then `PinCallbackReceiver` claims. `ConfigureActivity` claims too, or shows the quick-pick. Both go through `PinClaimer` (idempotent).
- Read dependencies in Glance code, receivers and workers with `WidgetEntryPoint.get(context)`. Tests set `WidgetEntryPoint.override`.

## Rules
- Never assume the launcher starts `ConfigureActivity` or sends `onDeleted` (realme: no `ConfigureActivity` (S4); `onDeleted` missing in P1b but delivered in the v0.5 exit check, #81). The callback claim is the primary path.
- Glance draws every size in the launcher's list (`SizeMode.Exact`). Bake only `MainSize` (portrait rule, dp-based, #96), and only after `SettledBake` (the realme sends a burst of single-size updates while a widget is dragged or removed, #102). Never add a bake per drawn size or per update.
- Never call `goAsync()` in a `GlanceAppWidgetReceiver` override: queue `WidgetLifecycleWorker` and call `super`.
- Weather (`weather/`, #154): widgets read the cache only (`WeatherRepository.cached`); fetches happen in `WeatherWorker` (hourly, on a network). Call `WeatherRefresher.refresh()` after anything that changes what the faces show (place, unit). Previews use `WeatherSample`, never the user's place. Never log the place label or coordinates.
- Daily maintenance (`MaintenanceWorker`, #148) deletes widget rows orphaned for 7 days and their files. Its reconcile is skipped when the launcher lists none of our widgets while active rows exist. Any new per-widget data must be deleted through the instance file rows or the cascade, or this pass will not clean it.
- Keep logic out of `ui/`: it is excluded from coverage, so anything testable goes in `render/`, `fabric/` or `lifecycle/`.
- Delete files only inside the app's `files`/`cache` folders (`WidgetLifecycle` checks).
- `FabricChoice.decode` must never throw: a bad row still renders the default cloth.
- No network or heavy work on the render path (01 §5); bakes go through `FabricRenderer`.
- Tests: `./gradlew :widgets:testDebugUnitTest` (Robolectric). New code needs 90% line coverage (CI diff-cover).
