# widgets: launcher widgets

## Purpose
Launcher widgets built on Glance: providers, rendering of the baked cloth, and the lifecycle (remove, restore). Built in v0.5 P1a (#78): the `clock-an0` provider skeleton (cloth only). The pin flow (`ConfigureActivity`, pin callback) is P1b; the dial and `AnalogClock` hands are W1.

## Module and key files
Module `:widgets`, package `com.widgets.widgetsapp.widgets`.
- `clock/ClockAnalog.kt`: `clock-an0` ids. Definition `clock-an0`, provider key `ClockAnalogProvider`, size class `2x2` (03 §3).
- `clock/ClockAnalogProvider.kt`: the `GlanceAppWidgetReceiver`; queues delete and restore work.
- `ui/ClockAnalogWidget.kt`: the `GlanceAppWidget` (`SizeMode.Exact`).
- `render/WidgetState.kt`: what one widget shows (claimed or not, fabric choice, texture key) and its bake spec.
- `fabric/FabricChoice.kt`: the stored fabric JSON (`widget_config.fabricJson`) and its `FabricSpec`.
- `lifecycle/WidgetLifecycle.kt`, `lifecycle/WidgetLifecycleWorker.kt`: remove and restore.
- `di/WidgetsModule.kt`: one `FabricRenderer` per process (bundled tiles), plus `WidgetEntryPoint`.
- `res/xml/clock_analog_info.xml`: 2×2, resizable, no periodic updates, no configure activity yet (P1b adds it).

## Render path (01 §5)
1. `provideGlance` reads the instance row with `WidgetRepository.instance(appWidgetId)`.
2. `WidgetState.of(...)`:
   - An active row gives its `FabricChoice`, and the texture key is the database `instanceId`. Because of that key, the look stays the same after a restore changes the `appWidgetId`.
   - No row, or an orphaned row, means "not claimed".
3. The spec uses the widget's exact size: dp × density, rounded, at least 1 px. Appearance `SYSTEM` follows the phone's dark theme.
4. The widget shows `FabricRenderer.placeholder` first (the cached bake, or the never-blank fallback). A claimed widget then bakes off the main thread (`LaunchedEffect`) and swaps the image in.
5. A widget that is not claimed shows the fallback cloth and the note "Not set up yet. Open the app to choose a fabric." P1b makes it open set-up.

## Stored fabric JSON
`FabricChoice` (kotlinx.serialization, `ConfigJson.default`):
- Keys: `preset` (default `ivory`), `appearance` (`LIGHT`, `DARK` or `SYSTEM`; default `SYSTEM`), `shade`, `stitch` (a `StitchStyle` name), `textureIntensity`, `weaveScale`, `zoom`, `backgroundOpacity`.
- The numeric key names match `FabricRanges` in core-data; `FabricSpec.normalized()` clamps the values.
- `decode` never throws: missing, unreadable or wrong-shaped JSON gives the default choice, with a `w` log. An unknown preset or stitch also falls back to the default.

## Lifecycle (01 §5 Cleanup, DATABASE_DESIGN §3.5)
- `GlanceAppWidgetReceiver` calls `goAsync()` itself, and its docs say an override must not call it again. So the receiver queues a one-time `WidgetLifecycleWorker` (WorkManager) and then calls `super`. This replaces DATABASE_DESIGN's "goAsync and a coroutine"; a worker also survives the process being killed. Glance does the same on some OEMs.
- **Delete:**
  1. Read the instance ids.
  2. `WidgetRepository.onDeleted`; the config and file rows cascade.
  3. Delete the returned files, but only inside the app's `files` and `cache` folders. Paths are normalised first; a path outside those folders is kept and logged.
  4. `FabricRenderer.evict(instanceId)` drops that widget's cached bakes.
- **Restore:**
  1. `onRestored(old, new)`.
  2. `reconcile(liveIds)`, using the ids the launcher has for this app's providers.
  3. Update every `clock-an0` widget.

## Tests
`./gradlew :widgets:testDebugUnitTest` (Robolectric 4.18.1, SDK 36; 14 tests):
- `FabricChoiceTest`: round trip, bad JSON, unknown values, SYSTEM appearance.
- `WidgetStateTest`: claimed, unclaimed and orphaned rows; pixel size; night mode.
- `WidgetLifecycleTest` (in-memory Room):
  - delete removes rows, files inside the app folders and cached bakes;
  - delete keeps files outside the app folders, and `../` paths;
  - restore remaps ids and orphans widgets the launcher lost.
- `WidgetLifecycleWorkerTest`:
  - the worker's job (`handle`) for restore, delete and no action;
  - the receiver queues work through a real WorkManager. Robolectric has no job scheduler, so `doWork` itself is not run; no `work-testing` dependency is used.
- `WidgetsModuleTest`: renderer creation; the entry point needs the Hilt application unless a test overrides it.
- Glance UI (`ui/`) is excluded from coverage (approved rule `*/ui/*`); it is checked on a device.

## Known limits
- The pin flow and set-up (P1b) are not built: a widget added now stays "not set up".
- No dial or hands yet (W1). No text colours drawn on the cloth yet; W1 uses `BakeResult.colors`.
- Not checked on a device yet: P1b's device check covers placing, two instances, remove and restore.
- `liveIds` covers `ClockAnalogProvider` only; each new provider must be added there.
