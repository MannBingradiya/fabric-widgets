# widgets: launcher widgets

## Purpose
Launcher widgets built on Glance: providers, rendering of the baked cloth, and the lifecycle (remove, restore). Built in v0.5 P1a (#78): the `clock-an0` provider skeleton (cloth only). P1b (#80): the pin flow (pin request, callback claim, quick-pick). The dial and `AnalogClock` hands are W1.

## Module and key files
Module `:widgets`, package `com.widgets.widgetsapp.widgets`.
- `clock/ClockAnalog.kt`: `clock-an0` ids. Definition `clock-an0`, provider key `ClockAnalogProvider`, size class `2x2` (03 §3).
- `clock/ClockAnalogProvider.kt`: the `GlanceAppWidgetReceiver`; queues delete and restore work.
- `ui/ClockAnalogWidget.kt`: the `GlanceAppWidget` (`SizeMode.Exact`).
- `render/WidgetState.kt`: what one widget shows (claimed or not, fabric choice, texture key) and its bake spec.
- `fabric/FabricChoice.kt`: the stored fabric JSON (`widget_config.fabricJson`) and its `FabricSpec`.
- `lifecycle/WidgetLifecycle.kt`, `lifecycle/WidgetLifecycleWorker.kt`: remove and restore.
- `pin/PinRequester.kt`, `pin/PinCallbackReceiver.kt`, `pin/PinClaimer.kt`, `pin/QuickPick.kt`: the pin flow.
- `di/WidgetsModule.kt`: one `FabricRenderer` per process (bundled tiles), the Glance `WidgetRefresher`, and `WidgetEntryPoint`.
- `ui/GlanceRefresher.kt`: redraws one widget after its row changes.
- `res/xml/clock_analog_info.xml`: 2×2, resizable, no periodic updates, `android:configure` = `ConfigureActivity`. There is no `configuration_optional`, so a widget added from the system picker gets the quick-pick, and no `reconfigurable`, so the launcher has no "change" entry yet.
- In `:app`: `pin/ConfigureActivity.kt`, `ui/configure/QuickPickScreen.kt`, and `ui/debug/PinDebugScreen.kt` (minimal debug screen, shown by `MainActivity`).

## Render path (01 §5)
1. `provideGlance` reads the instance row with `WidgetRepository.instance(appWidgetId)`.
2. `WidgetState.of(...)`:
   - An active row gives its `FabricChoice`, and the texture key is the database `instanceId`. Because of that key, the look stays the same after a restore changes the `appWidgetId`.
   - No row, or an orphaned row, means "not claimed".
3. The spec uses the widget's exact size: dp × density, rounded, at least 1 px. Appearance `SYSTEM` follows the phone's dark theme.
4. The widget shows `FabricRenderer.placeholder` first (the cached bake, or the never-blank fallback). A claimed widget then bakes off the main thread (`LaunchedEffect`) and swaps the image in.
5. A widget that is not claimed shows the fallback cloth and the note "Not set up yet. Tap to choose a fabric." A tap opens `ConfigureActivity` with its id.

## Stored fabric JSON
`FabricChoice` (kotlinx.serialization, `ConfigJson.default`):
- Keys: `preset` (default `ivory`), `appearance` (`LIGHT`, `DARK` or `SYSTEM`; default `SYSTEM`), `shade`, `stitch` (a `StitchStyle` name), `textureIntensity`, `weaveScale`, `zoom`, `backgroundOpacity`.
- The numeric key names match `FabricRanges` in core-data; `FabricSpec.normalized()` clamps the values.
- `decode` never throws: missing, unreadable or wrong-shaped JSON gives the default choice, with a `w` log. An unknown preset or stitch also falls back to the default.

## Pin flow (01 §5; S4: claim in the callback first)
1. `PinRequester.request(choice)`:
   - If the launcher can't pin, it returns `UNSUPPORTED`.
   - Otherwise it saves a pending placement (`clock-an0`, the fabric JSON, a `WidgetConfig`, expiry 2 min). `savePending` deletes expired rows first.
   - Then it calls `requestPinAppWidget` with a mutable, explicit success-callback `PendingIntent`.
2. `PinCallbackReceiver`: the system sends it with the new `appWidgetId`. It claims the row (`PinClaimer.claim`, which wraps `createFromPending`), then redraws the widget. It is a plain receiver, so it uses `goAsync()`.
3. `ConfigureActivity`, when the launcher starts it, or when an unset widget is tapped:
   - It sets `RESULT_CANCELED` first, then claims. Claiming is idempotent, so whichever of callback and activity runs second finds the instance already made.
   - With no fresh pending row, it shows the quick-pick: the five free presets, following the dark theme. A tap saves (`createFromChoice`), redraws and returns `RESULT_OK`.
   - It is edge-to-edge, with system back only.

## Device check (P1b, realme RMX3997, realme UI 7.0, Android 16)
Logcat was recorded to a file.
- **Pin with a saved row:** `pending saved id=1`, then `pin requested … accepted=true`, then `pin callback id=28`, then `claim appWidgetId=28: pending id=1 consumed`, then `pin claim id=28: ready`. The widget shows the Ivory cloth. This confirms the S4 callback claim on a device.
- `ConfigureActivity` was not started by this launcher, as in S4.
- **Two instances:** Ivory (id 28) and Indigo Dark (id 29), each with its own fabric. Ivory baked Dark because the phone is in dark mode (`SYSTEM`).
  - The fallback showed first, then the bake: 132.4 ms (Ivory, first bake of the process) and 63.3 ms (Indigo), at 292×292 px.
- **Remove: not confirmed (#81).** After removing Indigo and the Undo snackbar closing, `dumpsys appwidget` still lists id 29. The launcher never released it, so `onDeleted` never ran.
- **WorkManager blocked (#81):** after the app was swiped away, `OplusAppStartupManager` blocked `SystemJobService` for the app 5 times. This may affect Glance refreshes and the lifecycle worker while the app is closed.
- Not checked yet: the quick-pick path (this launcher's widget picker does not bind widgets, S4), restore, and other launchers (Pixel emulator, Samsung).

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
`./gradlew :widgets:testDebugUnitTest` (Robolectric 4.18.1, SDK 36; 22 tests):
- `PinFlowTest` (in-memory Room, Robolectric's `AppWidgetManager` with pin support on or off):
  - without pin support, nothing is saved;
  - a request saves a fresh pending row with the choice, a 2-minute expiry and the config, after purging expired rows;
  - claiming uses the row once and is idempotent;
  - an expired row leads to the quick-pick;
  - the quick-pick saves the choice and offers the five free presets;
  - the callback claims through the entry point, both directly and through `onReceive`.
- `FabricChoiceTest`: round trip, bad JSON, unknown values, SYSTEM appearance.
- `WidgetStateTest`: claimed, unclaimed and orphaned rows; pixel size; night mode.
- `WidgetLifecycleTest` (in-memory Room):
  - delete removes rows, files inside the app folders and cached bakes;
  - delete keeps files outside the app folders, and `../` paths;
  - restore remaps ids and orphans widgets the launcher lost.
- `WidgetLifecycleWorkerTest`:
  - the worker's job (`handle`) for restore, delete and no action;
  - the receiver queues work through a real WorkManager. Robolectric has no job scheduler, so `doWork` itself is not run; no `work-testing` dependency is used.
- `WidgetsModuleTest`: renderer creation, the Glance refresher; the entry point needs the Hilt application unless a test overrides it.
- Glance UI (`ui/`) is excluded from coverage (approved rule `*/ui/*`); it is checked on a device.

## Known limits
- realme: removed widgets are not released, and WorkManager is blocked after a swipe (#81).
- The quick-pick has only the free presets; Pro presets come with the entitlement work. There is no reconfigure entry yet.
- No dial or hands yet (W1). No text colours drawn on the cloth yet; W1 uses `BakeResult.colors`.
- Not checked on a device: quick-pick, restore, and launchers other than the realme.
- `liveIds` covers `ClockAnalogProvider` only; each new provider must be added there.
