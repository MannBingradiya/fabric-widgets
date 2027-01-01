# widgets: launcher widgets

## Purpose
Launcher widgets built on Glance: providers, rendering of the baked cloth, and the lifecycle (remove, restore). Built in v0.5 P1a (#78): the `clock-an0` provider skeleton (cloth only). P1b (#80): the pin flow (pin request, callback claim, quick-pick). W1a (#83): the dial and the system-driven `AnalogClock` hands. W1b (#85): the debug screen with a live preview, replaced by the Detail/Customise screen in `:feature` (U1b, #124). U1c (#126): the widget definition registry. W2a (#128): `clock-an1` (Classic Woven) on the same provider, per-definition dials, preview and pin, bundled Fraunces. W2b (#130): the provider table, the digital 2x2 provider with `clock-dg0` (Ocean) and `clock-dg1` (Serif), bundled DM Sans. W2c (#132): patch shape per provider and the oval 2x1 provider with `clock-ov0`, baked as a pill. W3a (#134): calendars `cal-cal1` (vertical 2x3 provider) and `cal-cal5` (on the oval provider), previews in each provider's cell ratio. W3b (#136): battery `bat-bat0` (ring, 2x2) and `bat-bat1` (dots, 4x1), redrawn every 15 min. W3c (#138): `app_shortcut` (1x1), the chosen app's icon and name; it opens the app. Weather (#154): `wx-wx0` Current Weather (2x2) and `wx-wx2` Three-day Forecast (4x2) from MET Norway, refreshed hourly.

## Module and key files
Module `:widgets`, package `com.widgets.widgetsapp.widgets`.
- `clock/ClockAnalog.kt`: the analog provider's ids: definitions `clock-an0` (default, also for widgets added from the system picker) and `clock-an1`, provider key `ClockAnalogProvider`, size class `2x2` (03 §3).
- `clock/ClockAnalogProvider.kt`, `clock/ClockDigitalProvider.kt`, `clock/ClockOvalProvider.kt`: the receivers, both on `provider/FabricWidgetReceiver.kt` (queues delete and restore work).
- `clock/ClockDigital.kt`: the digital provider's ids: definitions `clock-dg0` (default, also for widgets added from the system picker) and `clock-dg1`, provider key `ClockDigitalProvider`, size class `2x2`.
- `clock/ClockOval.kt`: the oval provider's ids: definitions `clock-ov0` (default) and `cal-cal5`, provider key `ClockOvalProvider`, size class `2x1`.
- `calendar/CalendarIds.kt`, `calendar/CalendarVerticalProvider.kt`: `cal-cal1` on `CalendarVerticalProvider` (2x3); `cal-cal5` on the oval provider.
- `calendar/CalendarFaces.kt`: prototype `R.cal` variants 1 and 5. `VerticalCalendarLayout` (uppercase weekday min(12.5% of height, 7.8% of width), day min(40% of width, 24% of height), month and year min(17% of height, 10.5% of width), 0.2 em gaps) and `OvalCalendarLayout` (day min(52% of height, 24% of width), weekday min(17% of height, 10.5% of width), month min(12.5% of height, 7.8% of width), 0.6 em gap); `CalendarText` patterns; `CalendarPainter` for previews. The prototype's event line is left out: no calendar permission in v0.9 (user decision). System-driven `TextClock`s roll the date over, so no midnight worker is needed.
- `battery/BatteryIds.kt`, `battery/BatteryProviders.kt`: `bat-bat0` on `BatteryRingProvider` (2x2) and `bat-bat1` on `BatteryDotsProvider` (4x1); both on `BatteryReceiver`, which starts the periodic redraw in `onEnabled` and cancels it in `onDisabled` once no battery widget is left.
- `battery/BatteryReader.kt`: the battery adapter (01 §3). `SystemBatteryReader` reads the sticky `ACTION_BATTERY_CHANGED` (no permission): percent from level and scale, charging when the status is charging or full; a missing reading is 0% (logged).
- `battery/BatteryFaces.kt`: prototype `R.bat` variants 0 and 1, baked as one bitmap the size of the patch (`BatteryPainter`). Ring: min(60% of height, 60% of width), track in ink at 15%, accent arc clockwise from 12 o'clock with round caps, the % in bold at min(19% of height, 13% of width), a bolt path in secondary ink below it while charging. Dots: the % (weight 500) and Charging / On battery on one row, then ten dots of 1.15 em, round(%/10) lit in accent, the rest ink at 16%.
- `weather/WeatherIds.kt`, `weather/WeatherProviders.kt`: `wx-wx0` on `WeatherNowProvider` (2x2) and `wx-wx2` on `WeatherForecastProvider` (4x2), the prototype's default sizes (user decision; the other sizes come later as their own providers). Both on `WeatherReceiver`, which starts the refresh on `onEnabled` and stops it on `onDisabled` when no weather widget is left.
- `weather/WeatherWork.kt`: `WeatherWorker`, unique periodic work `weather-refresh` every hour (user decision), only on a network, exponential backoff from 10 min; `weather-refresh-now` is a one-time run (REPLACE) when a widget is added, the place, the switch or the unit changes, or the app opens with weather widgets placed (`WeatherRefresher`, bound in `WidgetsModule`). `WeatherWork.run` fetches through `WeatherRepository.weather` (MET's cache rules) for `WeatherPlaceRepository.current()`, then redraws both providers. A failed fetch retries, at most 3 attempts per run; no place is not a failure. `WeatherEntryPoint` gives the worker and the widgets the weather repository, the place and the settings (tests replace it).
- `weather/WeatherSymbols.kt`: MET `symbol_code` to a `Condition` (clear, mostly clear, partly cloudy, cloudy, fog, light rain, rain, heavy rain, sleet, snow, thunder, unknown) and to one of the prototype's four icons (sun, partly cloudy, cloud, rain). The prototype has no night or snow icons: night uses the day icon, snow the cloud.
- `weather/WeatherView.kt`, `weather/WeatherFeed.kt`: the view a face shows. No place gives "Set a city in the app". A place with no data says why (`weather/WeatherWait.kt`, #157), checked in this order: "Weather not set up in this build" (no `metno.contact`), "Offline. Weather loads when connected" (no network with internet; `ACCESS_NETWORK_STATE`, allowed), "Weather unavailable. Retrying soon" (the last fetch for this place failed; `WeatherFailures` keeps that place's rounded key in the `weather_status` preferences, cleared by the next fresh fetch), else "Getting weather…"; otherwise the place label (the city text, or "My location" for the device place), the temperature in the Settings unit (whole degrees), the condition, the icon and three days (short weekday, icon, high, low). Data past its `Expires` shows "Updated <time>" in place of the condition (`wx-wx0` only). Widgets read the cache only (`WeatherRepository.cached`); the place label is shown, never logged.
- `weather/WeatherPainter.kt`, `weather/WeatherIcons.kt`, `weather/WeatherText.kt`: prototype `R.wx` variants 0 and 2 baked as one bitmap. `wx-wx0`: place (sm), temperature (min(44% h, 26% w), weight 600) and condition (md) on the left, the icon (min(46% h, 30% w)) on the right. `wx-wx2`: three columns of day (sm, bold), icon (min(36% h, 16% w)), high (md) and low (sm). Both draw the prototype's accent glow (top right, 28%) and shrink the text to fit inside the padding. The icons are the prototype's SVG paths in a 24-unit box; SVG arcs become `Path.arcTo` (`arcCentre`, SVG 1.1 F.6.5).
- `weather/WeatherSample.kt`: the previews' sample weather from the prototype (31°, partly cloudy; 33/24, 32/25, 30/24; "Surat"). Previews never show the user's place or data.
- `battery/BatteryUpdates.kt`: `BatteryWorker`, unique periodic work `battery-redraw` every 15 min (KEEP); `BatteryWork.redraw` updates both battery widgets. Each widget reads the battery when it renders, so a change shows within about 15 minutes (later in Doze).
- No power-event receiver, a deviation from 01 §6: on the realme (Android 16) the system skipped a manifest receiver for `ACTION_POWER_DISCONNECTED` and `ACTION_BATTERY_LOW/OKAY` with "Background execution not allowed" once the app was idle; it got `ACTION_POWER_CONNECTED` only right after the app was used (user decision: worker only).
- `shortcut/AppShortcutOptions.kt`: `AppShortcut` (ids, `EXTRA_PICK_APP`) and `AppShortcutOptions(packageName, activityName)`, stored in `WidgetConfig.options`. Its validator (`from`, `fromConfig`) treats a missing, blank, malformed or unreadable value as no app. Package and activity names are stored, never logged.
- `shortcut/InstalledApps.kt`: the package-manager adapter (01 §3). `SystemInstalledApps` lists launcher apps by label (this app left out), resolves the chosen activity (or the package's launcher activity when it was renamed) to a label, icon and launch intent, and loads picker icons. It sees only launcher apps, through the manifest's launcher-intent `<queries>` (no `QUERY_ALL_PACKAGES`, user approved).
- `shortcut/AppShortcutPainter.kt`: prototype `R.app` style "round", baked over the patch: the icon at min(70% of height, 56% of width) in a square with 28% corners (adaptive icons clipped to it with both layers, other icons drawn as they are), the label 0.25 em below in bold DM Sans at min(13.5% of height, 9% of width) in the guarded ink (user decision, not the prototype's white), ellipsized. With no app, a placeholder: ink at 16% with a 2x2 accent grid, dimmed when the app is missing.
- `shortcut/AppShortcutProvider.kt`, `shortcut/AppShortcutSetup.kt`: the 1x1 provider; the app step of set-up. `needsApp` is true for a set-up app shortcut when the tap asked for the picker, when it has no valid app, or when it was created more than 30 s ago (a launcher reconfigure; a fresh pin can also start set-up). `saveApp` keeps the fabric, stores the app and redraws.
- `render/PatchPixels.kt`: the patch inside a bake in pixels, and the prototype's em (16% of its short side).
- `clock/OvalFace.kt`: prototype `R.ov`. `OvalLayout.of(spec)`: the patch in pixels, time min(46% of height, 22% of width), weekday and date min(12.5% of height, 7.8% of width), gap 0.7 em (em = 16% of the short side); weekday `EEE`, date `d MMM`. `OvalPainter` draws it centred for previews.
- `provider/WidgetProviders.kt`: one `ProviderSpec` per provider (key, size class, definitions with the default first, receiver, patch shape, Glance widget; the oval provider is `PILL`, the others `ROUNDED_RECT`); `forDefinition(id)`, `forReceiver(class)`. `SystemProviderLookup` finds a placed widget's provider from the launcher's `AppWidgetProviderInfo`. The pin request, claim, quick-pick, redraw and restore code use it, so a new provider only needs an entry here.
- `clock/DigitalFace.kt`: prototype `R.dg` layout "L". `DigitalFace` per definition (`OCEAN` = DM Sans with the wave, `SERIF` = Fraunces; unknown ids get Ocean with a `w` log); time `h:mm` / `HH:mm` by the phone's 12/24-hour setting (user decision), date `EEE, d MMM`, weight 600, tracking −0.02. `DigitalLayout.of(spec)`: the patch in pixels, time min(38% of height, 23% of width), date min(12.5% of height, 7.8% of width), padding 8% of the short side but at least 12 dp (stitch clearance), wave 30% of the height. `WaveBaker`: the prototype wave path in the accent at 0.4 opacity, bottom corners rounded like the patch.
- `clock/DigitalPainter.kt`: draws the digital face on a bitmap for previews, laid out like the widget (no font padding, centred vertically).
- `clock/ClockFace.kt`: the prototype clock (`R.an`, dial 0) in its 100-unit box: 76 ticks (60 minute, 12 hour, 4 quarter) and the slim hour and minute hands.
- `clock/AnalogDial.kt`: one dial per definition (`forDefinition(id)`; unknown ids get Minimal with a `w` log). `MINIMAL` = dial 0 (`clock-an0`); `CLASSIC` = dial 1 (`clock-an1`): rings at radius 47 (0.8) and 44.5 (0.35), XII III VI IX at radius 34, size 9, Fraunces weight 600, hands 23 × 3.4 and 37 × 2.4.
- `clock/ClockFonts.kt`: the bundled Fraunces and DM Sans (`core-design` `res/font/fraunces.ttf`, `dm_sans.ttf`, D11), each loaded once; the system font if one cannot be read (logged).
- `clock/ClockBaker.kt`: draws a dial (rings, ticks, numerals), hour hand and minute hand (with the accent centre cap) as square bitmaps for `AnalogClock`; small LRU cache per size, dial and colours.
- `clock/ClockGeometry.kt`: the clock square, centred on the patch, 12 dp inside its edge (clears the stitch line).
- `res/layout/widget_clock_an0.xml`: the `AnalogClock` shown through Glance `AndroidRemoteViews`.
- `res/layout/widget_cal_cal1.xml`, `widget_cal_cal5.xml`: the calendar `TextClock`s (`EEEE` all caps, `d` in Fraunces 700, `MMMM yyyy`; `d`, `EEE` all caps, `MMMM`).
- `res/layout/widget_clock_ov0.xml`: one centred row: the time `TextClock`, then a column with the weekday (bold) over the day and month, in DM Sans. Sizes, the gap and colours are set in code.
- `res/layout/widget_clock_dg0.xml`, `widget_clock_dg1.xml`: one layout per font (spike S3 method: `android:fontFamily` and `fontVariationSettings` in XML): the wave `ImageView` and `TextClock`s for time and date. Sizes, padding, colours and the wave height are set in code.
- `preview/PreviewRenderer.kt`: the live preview as one bitmap (shown by the Detail screen and the cards in `:feature`, through `DetailBackend`): the cloth baked like the widget, then the definition's face at the current time (analog dial and hands, digital time, date and wave, the oval clock, or a calendar), sized by the provider's cell ratio (`frameSize`: 2x1 is 2:1, 2x3 is 2:3) and shape, in `BakeResult.colors`.
- `ui/FabricCloth.kt`: the shared baked cloth (main-size bake, settle wait, set-up note) in the provider's patch shape, with a face slot, a tap intent for a claimed widget, and a face key (a new key, such as a battery reading, prepares the face again without a new bake); `PatchFace` and `PatchViews` place `RemoteViews` exactly over the patch, `PatchBitmap` and `PatchImage` a baked face with its content description.
- `ui/AppShortcutWidget.kt`: resolves the app in `provideGlance`; a tap opens the app, or, with no app or a missing one ("Choose app" / "App not installed"), `ConfigureActivity` on the app picker. TalkBack reads "Open <app>".
- `ui/BatteryWidgets.kt`: `BatteryRingWidget` and `BatteryDotsWidget`; TalkBack reads "Battery 78%, Charging".
- `ui/WeatherWidgets.kt`: `WeatherNowWidget` and `WeatherForecastWidget` read `WeatherFeed.load` when they render; TalkBack reads "Surat, 31°, Partly cloudy" (or the message). `weatherBitmap` is shared with the previews.
- `ui/ClockAnalogWidget.kt`, `ui/ClockDigitalWidget.kt`, `ui/ClockOvalWidget.kt`, `ui/CalendarVerticalWidget.kt`: the `GlanceAppWidget`s (`SizeMode.Exact`). The oval widget picks the clock or the calendar face by definition. Weekdays use the accent, dates the secondary ink. The digital face sits on the patch: time in ink, date in secondary ink, both guarded against the baked pixels.
- `render/WidgetState.kt`: what one widget shows (claimed or not, fabric choice, texture key) and its bake spec.
- `render/MainSize.kt`: the one launcher size that gets a full bake (#96).
- `render/SettledBake.kt`: waits for the widget size to settle before a bake (#102).
- `fabric/FabricChoice.kt`: the stored fabric JSON (`widget_config.fabricJson`) and its `FabricSpec`, in the shape the provider passes.
- `lifecycle/WidgetLifecycle.kt`, `lifecycle/WidgetLifecycleWorker.kt`: remove and restore. `WidgetLifecycle.maintain` and `lifecycle/MaintenanceWork.kt` (`MaintenanceWork`, `MaintenanceWorker`): the daily maintenance pass (K1, #148).
- `pin/PinRequester.kt`, `pin/PinCallbackReceiver.kt`, `pin/PinClaimer.kt`, `pin/QuickPick.kt`: the pin flow.
- `pin/SetUpFlow.kt` (#140): set-up's decisions without the activity. `start` claims the pending placement (`Done`), else returns `QuickPick`; a claimed app shortcut that needs its app returns `PickApp(null)`. `fabricChosen` saves the fabric (`Done`) or, for an app shortcut, returns `PickApp(choice)`; `appChosen` saves the fabric and app together, or only the app for a widget already set up. `ConfigureActivity` only shows the step it gets.
- `registry/WidgetDefinition.kt`, `registry/WidgetDefinitionRegistry.kt`: the bundled catalogue (03 §3, §4) read from `assets/registry/definitions.json`: `get(id)`, `all()`, `byCategory(c)`, `byWave(w)`, `categories()`. Entries: `clock-an0` "Analog · Minimal Linen" and `clock-an1` "Analog · Classic Woven" (prototype names as placeholders; category `clock`, family `analog_clock`, tier FREE, wave `v0.9`, size 2x2, update policy `system_driven`, no capabilities). `defaultAccent` is left out until the accent table (03 §5) has its source. A broken or duplicate entry throws: the file is bundled, and `WidgetDefinitionRegistryTest` reads it, so the tests fail first.
- `di/WidgetsModule.kt`: one `FabricRenderer` per process (bundled tiles), the Glance `WidgetRefresher`, the registry (singleton, read on first use), and `WidgetEntryPoint`.
- `ui/GlanceRefresher.kt`: redraws one widget after its row changes, through its provider's Glance widget.
- `res/xml/clock_oval_info.xml`: 2×1 (min 110 × 40 dp), otherwise like the others. `calendar_vertical_info.xml`: 2×3 (min 110 × 180 dp). `battery_ring_info.xml`: 2×2; `battery_dots_info.xml`: 4×1 (min 250 × 40 dp). `app_shortcut_info.xml`: 1×1 (min 40 × 40 dp), `reconfigurable`.
- `res/xml/clock_analog_info.xml`, `clock_digital_info.xml`: 2×2, resizable, no periodic updates, `android:configure` = `ConfigureActivity`. There is no `configuration_optional`, so a widget added from the system picker gets the quick-pick. Only the app shortcut is `reconfigurable`.
- In `:app`: `pin/ConfigureActivity.kt`, `ui/configure/QuickPickScreen.kt`, and, in `:feature`, `detail/` (Detail/Customise, U1b #124; it replaced the v0.5 debug screen and `SliceSelection`) and Home, Explore and Favourites, which read the registry (U1c #126).

Adding a definition (03 §4): an entry in `definitions.json` + family config model and validator + renderer + data source (if needed) + tests + catalogue assets. Map the definition to its provider in `provider/WidgetProviders.kt` (a new provider also needs its receiver, `appwidget-provider` xml and manifest entry); `WidgetDefinitionRegistryTest` fails when a bundled definition has no provider or the provider's size class is not supported. `PreviewRenderer` draws analog and digital clocks.

## Debug screen (W1b, PLAN_02 "Minimal UI for the slice")
- Chips for material (Linen, Denim), appearance (Light, Dark, System; user decision), preset and stitch (Running, Topstitch, Blanket, None).
- The preset list is every preset of the material. Pro presets are labelled "Pro" and not locked until the billing work (user decision).
- The live preview is a 180 dp square. It redraws when a choice changes (the previous bake is cancelled) and every 30 s, so the hands follow the clock. Its bake key is `preview`, so it never shares a texture offset with a real widget.
- "Add to home screen" calls `PinRequester.request` with the chosen `FabricChoice` and shows the result.

## Render path (01 §5)
1. `provideGlance` reads the instance row with `WidgetRepository.instance(appWidgetId)`.
2. `WidgetState.of(...)`:
   - An active row gives its `FabricChoice`, and the texture key is the database `instanceId`. Because of that key, the look stays the same after a restore changes the `appWidgetId`.
   - No row, or an orphaned row, means "not claimed".
3. The spec uses the widget's exact size: dp × density, rounded, at least 1 px. Appearance `SYSTEM` follows the phone's dark theme.
4. The widget shows `FabricRenderer.placeholder` first (the cached bake, or the never-blank fallback). A claimed widget then bakes off the main thread (`LaunchedEffect`) and swaps the image in.
   - Glance draws one copy per size in the launcher's `OPTION_APPWIDGET_SIZES` (`SizeMode.Exact`). Only the main size is baked (#96): the portrait size (minimum width × maximum height from the launcher's options), matched to the closest listed size within 0.5 dp. With no list, the portrait size itself; with neither a list nor min and max sizes, every drawn size is baked (Glance then draws one). The rule works in dp, so it is the same on every screen size and density.
   - A size that is not cached waits 500 ms before its bake (`SettledBake`, #102). The realme launcher sends one size update about every 220 ms while a widget is dragged or removed; each new size cancels the waiting bake, so a burst ends in one bake, or none if the widget is removed. A cached size draws at once.
   - Other sizes keep the placeholder, and their clock uses the plain resolved colours (`ColorResolver.resolve`) instead of the colours guarded against a bake.
   - Then the clock bitmaps are drawn on `Dispatchers.Default`, with the ink and accent from `BakeResult.colors` (guarded against the baked pixels, #76), and the `AnalogClock` appears.
   - `setIcon` sets `setDial`, `setHourHand` and `setMinuteHand` (API 31+). The system turns the hands, so the time stays right with no update work (also if WorkManager is blocked, as seen once in P1b, #81).
   - No second hand (01 §5: no seconds in widgets).
5. A widget that is not claimed shows the fallback cloth and the note "Not set up yet. Tap to choose a fabric." A tap opens `ConfigureActivity` with its id.

## Stored fabric JSON
`FabricChoice` (kotlinx.serialization, `ConfigJson.default`):
- Keys: `preset` (default `ivory`), `appearance` (`LIGHT`, `DARK` or `SYSTEM`; default `SYSTEM`), `shade`, `stitch` (a `StitchStyle` name), `textureIntensity`, `weaveScale`, `zoom`, `backgroundOpacity`.
- The numeric key names match `FabricRanges` in core-data; `FabricSpec.normalized()` clamps the values.
- `decode` never throws: missing, unreadable or wrong-shaped JSON gives the default choice, with a `w` log. An unknown preset or stitch also falls back to the default.

## Pin flow (01 §5; S4: claim in the callback first)
1. `PinRequester.request(definitionId, choice, app)`; `app` is the chosen app of an app shortcut, stored in the config's options:
   - A definition without a provider in `WidgetProviders` returns `REFUSED` (logged, no pending row).
   - If the launcher can't pin, it returns `UNSUPPORTED`.
   - Otherwise it saves a pending placement (the definition id, its provider key, the fabric JSON, a `WidgetConfig`, expiry 2 min). `savePending` deletes expired rows first.
   - Then it calls `requestPinAppWidget` with a mutable, explicit success-callback `PendingIntent`.
2. `PinCallbackReceiver`: the system sends it with the new `appWidgetId`. It claims the row (`PinClaimer.claim`, which finds the widget's provider and wraps `createFromPending` for that provider's key), then redraws the widget. A widget whose provider is unknown is not claimed (logged). It is a plain receiver, so it uses `goAsync()`.
3. `ConfigureActivity`, when the launcher starts it, or when an unset widget is tapped:
   - It sets `RESULT_CANCELED` first, then claims. Claiming is idempotent, so whichever of callback and activity runs second finds the instance already made.
   - With no fresh pending row, it shows the quick-pick: the five free presets, following the dark theme. A tap saves (`createFromChoice`, with the provider's default definition), redraws and returns `RESULT_OK`.
   - An app shortcut also gets the app picker: after the quick-pick (saved together through `saveChoice(…, app)`), or for a claimed widget when `AppShortcutSetup.needsApp` says so (`saveApp`). The decisions live in `SetUpFlow`.
   - It is edge-to-edge, with system back only.

## Device check (P1b, realme RMX3997, realme UI 7.0, Android 16)
Logcat was recorded to a file.
- **Pin with a saved row:** `pending saved id=1`, then `pin requested … accepted=true`, then `pin callback id=28`, then `claim appWidgetId=28: pending id=1 consumed`, then `pin claim id=28: ready`. The widget shows the Ivory cloth. This confirms the S4 callback claim on a device.
- `ConfigureActivity` was not started by this launcher, as in S4.
- **Two instances:** Ivory (id 28) and Indigo Dark (id 29), each with its own fabric. Ivory baked Dark because the phone is in dark mode (`SYSTEM`).
  - The fallback showed first, then the bake: 132.4 ms (Ivory, first bake of the process) and 63.3 ms (Indigo), at 292×292 px.
- **Remove: not confirmed (#81).** After removing Indigo and the Undo snackbar closing, `dumpsys appwidget` still lists id 29. The launcher never released it, so `onDeleted` never ran.
- **WorkManager blocked (#81):** after the app was swiped away, `OplusAppStartupManager` blocked `SystemJobService` for the app 5 times. This may affect Glance refreshes and the lifecycle worker while the app is closed.
- Not checked yet: the quick-pick path (this launcher's widget picker does not bind widgets, S4), restore, and other launchers (Samsung, if used; the Pixel emulator was dropped in favour of the realme, #91).

## Device check (W1a, realme RMX3997, Android 16)
Logcat was recorded to a file; the look was confirmed by the user.
- The app update redrew widgets 28 (Ivory) and 29 (Indigo). Each showed the fallback first, then the bake, then `clock bitmaps baked 196px` (98 dp clock on a 146 dp widget). No inflate or `ActionException` errors on the launcher side.
- Ticks and both hands visible, correct time, the minute hand moves. The centre cap is the accent colour, the ticks are readable on the Dark cloth, and the size looks right.
- The bakes took 598 ms and 755 ms, run at the same time right after the process started (P1b: 63 to 132 ms). Re-check with the E1 timing re-run.
- Not checked: Light appearance on the device, resize, other launchers.

## Device check (W1b, realme RMX3997, Android 16)
Logcat was recorded to a file. The recording stopped by itself partway, so later taps are confirmed by the user only.
- Changing material, preset (ivory, washed, slate, ecru, indigo) and stitch (Running, Blanket, None, Topstitch) redrew the preview each time. Preview bakes took 47 to 78 ms at 360 px; the first one of the process took 461 ms.
- Pro presets carry the "Pro" label (user).
- Pin from the screen: `pending saved id=5`, then `pin callback id=32`, then `pending id=5 consumed`, then the widget drew indigo with Running stitch. The user confirmed that the widget matches the preview.
- Light turns the preview light (user only; not in the log).
- A swipe from recents made realme remove the app process (`remove task`); the widgets then redrew in a new process.

## Device check (v0.5 exit, #95, realme RMX3997, Android 16)
Logcat was recorded to files and the database was copied (`run-as`) before and after the phone restart; items seen only on screen are marked (user).
- **Bake time** (FabricEngine timing log, debug build):
  - widget cloth 292×292 px (2x2): 29 bakes, 21.5–244.6 ms, median 43.1 ms; ten pins in a row baked in 21.5–28.2 ms;
  - preview 360×360 px with free memory: 30 bakes, median 42.1 ms, max 157.6 ms (first bake of the process);
  - preview 360×360 px while realme reported heavy memory pressure (`OsenseKillAction`, 0 MB available): 12 bakes, median 140.0 ms, max 433.8 ms;
  - wide sizes: 460×348 px 107.9–127.4 ms, 624×348 px 176.4–236.3 ms, both measured while other sizes baked in parallel (next item).
- **Size bursts bake every step.** 32 bakes of 11 sizes per widget (widths 296, 460, 624 px × heights 348–1068 px), 107.9–479.0 ms, median 211.2 ms, missing the 100 ms budget. First read as one resize with an 11-size list (#96); the launcher's own log (`updateAppWidgetOptions`) later showed a burst of single-size updates about 220 ms apart, each just before the widget was removed, so a drag or removal, not a resize (#102). Fixed by waiting for the size to settle.
- **Removal bursts after the fix (#102, #104):** removing 5 widgets sent 59 single-size updates in 5 bursts (8 to 16 each, 70–220 ms apart, each ending with 146×146 twice before `APPWIDGET_DELETED`). 1 bake ran (624×1068, 479.5 ms: one step held about 890 ms, longer than the 500 ms wait); the other 4 bursts baked nothing. Every removal was cleaned up (`widgets deleted: 1 ids`). The wait stays at 500 ms: a longer one delays every new widget's cloth.
- **Cold start:** when the process started for an update, 4 widgets baked their 2x2 cloth in parallel at 267.7–303.8 ms each (single warm bakes: 21–43 ms).
- **Two instances with different fabrics:** widget 10 Midnight, System appearance, Blanket; widget 11 Ivory, Light, Blanket (both claimed in the pin callback; ten more widgets, 12–21, were placed in the same session).
- **App restart** (`am force-stop`): both widgets kept their cloth (user); the system still held their views.
- **Phone restart** (`adb reboot`):
  - the database before and after: same instances and identical `widget_config` rows (fabric JSON unchanged) for every widget still placed;
  - after boot the system started the app for an update; that process wrote no log line and was killed as empty after 31 s, and the system then held views for only 4 of 12 widgets; the launcher still showed cloth on all of them (user), likely its own copy;
  - on the next update every remaining widget redrew from its stored config (`provideGlance … claimed=true` for ids 10–18).
- **Removal:** this time the realme launcher released removed ids and cleanup ran: ids 7, 8, 9 before the restart and 19, 20, 21 after it (`widgets deleted: 1 ids`, rows gone). See #81 for the earlier opposite result.
- **Swipe check (#81):** after a swipe from recents (`remove task`), the system started the app again for a widget update 14 s later; WorkManager ran Glance's `SessionWorker` (`onStartJob`) with no `prevent start … SystemJobService`. Removing a widget while the app was closed delivered `APPWIDGET_DELETED`, and `WidgetLifecycleWorker` deleted the row and 6 cached bakes in 0.2 s (`SUCCESS`). Default battery settings (no exemption). The P1b blocking did not repeat.
- The debug screen pinned a different stitch than the user intended twice (Blanket instead of Running). Re-check (#99): 4 of 4 pins matched the last previewed stitch, and in both cases a chip was changed again before the tap (Running was never previewed for Ivory before its pin). So a mis-tap, not a bug; the `pin requested` log line now names the pinned preset, appearance and stitch.

## Device check (W3c follow-up, #140, realme RMX3997, Android 16)
- W3c could not check adding a widget from the launcher's own widget list. A live log recording (log buffer raised to 16M for the check, then set back to 256K) showed that all four widgets added during it (110, 111 app shortcuts, 112 battery dots, 113 analog clock) came from the in-app Add to home screen button (`CONFIRM_PIN_APPWIDGET`, then `pin claim … ready`). `ConfigureActivity` never started.
- So there is no evidence of a bug in the widget-list path, and it is still not checked on a device. `SetUpFlowTest` covers its decisions in code (user decision).

## Device check (weather, #154, realme RMX3997, Android 16)
A partial check: the build had no `metno.contact`, so no request reached MET Norway. The user chose to record what was confirmed and leave the rest for a later round.
- Confirmed from the log, the WorkManager database and the widget service:
  - Four `wx-wx0` widgets placed from Detail (Ivory and Indigo, Light and System appearance, a blanket stitch). Each placement was accepted and claimed by `WeatherNowProvider`.
  - `weather-refresh` queued as periodic work: every hour, connected network only, exponential backoff from 10 minutes. It ran once.
  - A one-time refresh ran when a widget was added, when the unit changed, when "Use my location" was turned on and when the app opened. Each run redrew the placed widgets.
  - With "Use my location" off and no city place, the run found no place (`place=false`) and the widgets drew the message face.
  - With it on, the device place was found and used (`place=true`). The request was skipped for the missing contact, the run counted as failed (`fresh=false`) and is retried.
- Not checked yet: the `wx-wx2` forecast on the phone (it was not placed), the face text as seen on the home screen, the credit on Detail and the Data section in Licences on the phone, removing the last widget, and a real fetch with a contact.
- Found: the realme's own geocoder fails even with Location on (see `core-data.md`, Known limits). Fixed by the bundled city list (#156).

## Device check (weather with a MET contact, #158, realme RMX3997, Android 16)
The full check, on a debug build with `metno.contact` set (a public website contact, chosen by the user for this check).
- From the log and the widget service:
  - Opening the app sent one request: `weather fetch: HTTP 200`, `weather fetched: 3 days`. The next six refreshes in the same minutes read the cache without a request (MET's `Expires`).
  - `wx-wx2` was placed from its own Detail page and claimed by `WeatherForecastProvider`; it drew with data (`Ready`). Two more `wx-wx0` placed the same way also drew with data.
  - Saving the city again gave `SAVED` through the bundled list. The device fix was unavailable, so the stored place stayed in use.
  - Removing the weather widgets one by one: each removal deleted its row; with one left the worker was kept; removing the last cancelled `weather-refresh`. Adding a weather widget again scheduled it again.
  - No crash.
- Confirmed by the user on screen: the forecast shows three weekdays with icons, highs and lows; Current Weather shows the place, temperature and condition; "Data from MET Norway" is under the weather preview on Detail; Licences has a Data section with MET Norway and GeoNames.
- This meets v0.5 exit 5 ("weather in the app from MET Norway, checked on the realme").

## Lifecycle (01 §5 Cleanup, DATABASE_DESIGN §3.5)
- `GlanceAppWidgetReceiver` calls `goAsync()` itself, and its docs say an override must not call it again. So the receiver queues a one-time `WidgetLifecycleWorker` (WorkManager) and then calls `super`. This replaces DATABASE_DESIGN's "goAsync and a coroutine"; a worker also survives the process being killed. Glance does the same on some OEMs.
- **Delete:**
  1. Read the instance ids.
  2. `WidgetRepository.onDeleted`; the config and file rows cascade.
  3. Delete the returned files, but only inside the app's `files` and `cache` folders. Paths are normalised first; a path outside those folders is kept and logged.
  4. `FabricRenderer.evict(instanceId)` drops that widget's cached bakes.
- **Restore:**
  1. `onRestored(old, new)`.
  2. `reconcile(liveIds)`, using the ids the launcher has for every provider in `WidgetProviders`.
  3. Update every widget of every provider.
- **Daily maintenance (K1, #148):** `MaintenanceWorker` is unique periodic work `daily-maintenance`: every 24 h, KEEP, and only when the battery is not low. `FabricApp.onCreate` schedules it on every start; a queued one is kept. `WidgetLifecycle.maintain(liveIds)` does:
  1. `purgeExpiredPending()`.
  2. `reconcile(liveIds)`. It is skipped, with a `w` log, when the launcher lists none of our widgets while ACTIVE rows exist: a real removal already deletes the row, so that is most likely a launcher glitch.
  3. `purgeOrphansOlderThan(ORPHAN_GRACE_MILLIS)` (7 days), then the returned files are deleted with the same inside-app-folders check as removal.
  4. One `i` log with counts only (`MaintenanceResult`).
  - Cached bakes of purged orphans are not evicted; the cache is in memory and the LRU drops them.
  - Then `WeatherRepository.purgeOld()` drops weather snapshots fetched more than 7 days ago (#154). The defaults (7-day grace, the zero guard) were chosen by Claude after the user said "continue" and can be changed.
  - Realme check (#148): after the debug install the job was queued (`daily-maintenance`, battery not low, 24 h). WorkManager's record showed one finished period (`period_count` 1): the first run happened when the process started after the install. A forced `cmd jobscheduler run` was declined ("being executed before schedule"): WorkManager does not run periodic work early. The database then matched the launcher: 4 widgets, 4 ACTIVE rows, 0 orphaned, 0 pending. Nothing was stale, so the orphan, 7-day delete and zero-guard paths were not exercised on the device; the unit tests cover them.

## Face golden tests (T1)
- `WidgetGoldenTest` renders every shipped definition (12, read from the registry) through `PreviewRenderer`: the widget's cloth bake and face painters, in the provider's shape and cell ratio. Each is rendered in Linen (Ivory) and Denim (Indigo), Light and Dark, at a 120 dp preview (240 px on the long side, density 2). That makes 48 references.
- Fixed inputs: 10:09 on a fixed date (`LocalDate.EPOCH`, passed through `PreviewRenderer`'s `today` source), the battery at 64% on battery (a fake sticky `ACTION_BATTERY_CHANGED`), the app shortcut as its placeholder tile, and the weather faces with `WeatherSample`. At this size a 4x2 patch is about 36 dp tall, so the forecast text is small; a realistic 4x2 render was checked by eye.
- References: `widgets/src/test/resources/golden/<definition>_<preset>_<light|dark>.png` (about 3.1 MB). They are our own renders: a regression check. The comparison is the E4 `GoldenImage` (same tolerance), shared from `core-fabric`'s test fixtures.
- The same 48 cases check contrast: the guarded ink, secondary ink and accent meet 5.0 / 4.7 / 3.2 against `textBackground` of the baked cloth. This check found #143 (Ivory Dark ink on the vertical calendar at 4.97), fixed in the guard by #144.
- On failure, expected, actual and diff images go to `widgets/build/reports/golden/` (CI uploads them in `build-test-reports`). Re-record on purpose: `./gradlew :widgets:testDebugUnitTest "-Pgolden.record"`, look at the PNGs, and commit them with the change and the reason.
- Not covered: the digital, oval and calendar widgets draw their text with `TextClock` on the device, which Robolectric does not render. The goldens lock in the preview painters, which match those faces by design.

## Regression matrix (T1)
`WidgetMatrixTest` runs the same checks for every provider in `WidgetProviders.ALL` (9) and every definition they host (12). A new provider is covered as soon as it joins the table.
- Provider XML (read through the receiver's `android.appwidget.provider` meta-data): target cells equal the size class, the minimum is Android's 70n − 30 dp per side, resizable both ways, `updatePeriodMillis` 0, `ConfigureActivity` as the configure activity, a description, home screen category. The XMLs have no `previewImage` or `previewLayout` yet.
- Resize: bakes at the XML minimum, the target cells (80 dp each) and a large 340 × 420 dp box, in Ivory and Indigo, Light and Dark, at density 2. Each bake has the spec's size and a clipped corner, and the guarded ink, secondary ink and accent meet 5.0 / 4.7 / 3.2 on the baked pixels.
- Process death: rows written to a file database are read back by a new database object, and `WidgetState.of` returns the stored definition and fabric choice.
- Removal and restore: every definition's row follows the restore remap, and deleting removes it.

## Tests
`./gradlew :widgets:testDebugUnitTest` (Robolectric 4.18.1, SDK 36; 138 tests):
- `MaintenanceTest`: a lost widget is orphaned, kept through the grace period, then deleted with its file inside the app folders (a file outside is kept); expired pending rows go and fresh ones stay; a widget seen again is revived and kept; an empty launcher list with active rows skips reconcile; an empty database reconciles; the work runs through `WidgetEntryPoint`; the daily request is 24 h with battery-not-low and is queued once. `MaintenanceWorker.doWork` is not unit-tested (no work-testing library); it calls `MaintenanceWork.run`, which is.
- `WidgetGoldenTest` (native graphics, T1 #142): see "Face golden tests (T1)" below.
- `WidgetMatrixTest` (native graphics, T1 #146): see "Regression matrix (T1)" below.
- `PreviewRendererTest` (native graphics): hand angles for a given time, preview size, accent cap on the centre with the cached cloth left untouched, hands turned to 15:00, System follows the frame's night flag, the injected constructor.
- `ClockFaceTest`: tick count, minute, hour and quarter ticks, hand sizes (prototype dial 0).
- `AnalogDialTest`: Minimal is dial 0, Classic matches prototype dial 1, definitions pick their dial.
- `PinFlowTest` also: `clock-an1` pinned to the analog provider with its own id; an unknown id refused without a row; a `clock-dg1` pending row claimed by a digital widget only; quick-pick on a digital widget saves `clock-dg0`; a widget with no known provider is neither claimed nor saved.
- `WidgetProvidersTest`: definitions and receivers map to their provider, the system lookup reads the launcher record, the refresher skips a widget without a provider.
- `DigitalFaceTest` (native graphics): faces per definition, layout units (square and wide), 12/24-hour time and the date, the wave colour, opacity, crest and rounded corners, the painter's text and wave.
- `PreviewRendererTest` also: digital text for both faces, the wave on Ocean only; the oval preview is a 360 × 180 pill with text.
- `SetUpFlowTest`: a pinned clock is claimed; a clock and an app shortcut added from the launcher's widget list get the quick-pick (and the app step, nothing saved before it); a pinned shortcut with an app is done unless a tap asks for the picker; one without an app gets it.
- `AppShortcutTest` (native graphics): the options validator and round trip; launcher apps sorted without this app, resolve, a renamed activity, a missing app; the painter's sizes, a plain and an adaptive icon (clipped corner), the placeholder and the dimmed missing glyph, the label; the face descriptions and the pick-app intent; when set-up asks for the app, and saving it. `PinFlowTest` keeps the app through pin and quick-pick; `PreviewRendererTest` draws the square shortcut preview.
- `WeatherTest` (native graphics, #154): MET symbols to conditions and icons; degrees in both units; the view for no place, no data, fresh and stale ("Updated 2:05 PM"); `arcCentre` against the prototype cloud; faces at the patch size (large, small, tiny) and `fit`; the feed's city, device and no-place labels; `WeatherWork.run` (fetch, offline, stale, no place); face descriptions; scheduling, refresh and cancel. `FakeWeather.kt`: `FakePlaces`, `FakeSettings`, `FakeWeatherDeps` (a real `WeatherRepository` on an in-memory database with a fake MET answer). `MaintenanceTest` also: the weather purge.
- `BatteryTest` (native graphics): reading level, scale and status; the sticky broadcast; arc sweep and lit dots; the ring's arc from 12 clockwise and the bolt only while charging; eight lit dots at 78%; the worker queued once and cancelled without widgets, kept while one is left. `BatteryWorker.doWork` is not unit-tested (no work-testing library); it calls `BatteryWork.redraw`, which is.
- `CalendarFacesTest` (native graphics): patch pixels and em, both layouts' units, date patterns, the painters centre their column and row with the accent weekday.
- `PreviewRendererTest` also: `frameSize` by cell ratio; calendar previews in 2:3 and 2:1 with text. `PinFlowTest` also: both calendars pinned to their providers.
- `OvalFaceTest` (native graphics): layout units, weekday and date, the painter centres the row with an accent weekday.
- `PinFlowTest` also: `clock-ov0` pinned and claimed by the oval provider (size class `2x1`). `WidgetStateTest` also: the spec carries the provider shape. `WidgetProvidersTest` also: the oval provider, its widget and its `PILL` shape.
- `WidgetStateTest` also: the definition from the row or the provider default.
- `ClockBakerTest` (native graphics): size and density, ink ticks with a clear centre, hands at 12, accent cap on the minute hand, cache, size check, opacity, the Classic ring, numerals and wider hands, the font loaded once.
- `ClockGeometryTest`: shadow margin and inset, short side of a wide widget, never 0.
- `PinFlowTest` (in-memory Room, Robolectric's `AppWidgetManager` with pin support on or off):
  - without pin support, nothing is saved;
  - a request saves a fresh pending row with the choice, a 2-minute expiry and the config, after purging expired rows;
  - claiming uses the row once and is idempotent;
  - an expired row leads to the quick-pick;
  - the quick-pick saves the choice and offers the five free presets;
  - the callback claims through the entry point, both directly and through `onReceive`.
- `FabricChoiceTest`: round trip, bad JSON, unknown values, SYSTEM appearance.
- `WidgetStateTest`: claimed, unclaimed and orphaned rows; pixel size; night mode.
- `SettledBakeTest`: settle time longer than the launcher's burst gap, a cached size bakes at once, a new size waits then bakes, a burst of sizes ends in one bake, cancelled during the wait means no bake.
- `MainSizeTest`: no list (portrait size), no list and no min/max (bake all), one size, portrait and landscape, an 11-size list (one baked), list without min/max, fractional dp tolerance, the same dp rule on small and large screens, reading the options bundle.
- `WidgetLifecycleTest` (in-memory Room):
  - delete removes rows, files inside the app folders and cached bakes;
  - delete keeps files outside the app folders, and `../` paths;
  - restore remaps ids and orphans widgets the launcher lost.
  - `RestoreFlowTest` (T1, #168), end to end through `WidgetLifecycleWorker` with widgets bound in Robolectric's launcher: after `onRestored` with overlapping ids each widget is claimed under its new id with its own `FabricChoice` and texture key; a widget the launcher did not bring back is orphaned; a widget drawn before the remap shows the set-up note until the redraw; app data restored without its widgets (a reinstall) is orphaned by the daily maintenance.
- `WidgetLifecycleWorkerTest`:
  - the worker's job (`handle`) for restore, delete and no action;
  - the receiver queues work through a real WorkManager. Robolectric has no job scheduler, so `doWork` itself is not run; no `work-testing` dependency is used.
- `WidgetsModuleTest`: renderer creation, the Glance refresher and provider lookup; the entry point needs the Hilt application unless a test overrides it.
- Glance UI (`ui/`) is excluded from coverage (approved rule `*/ui/*`); it is checked on a device.

## Device check (widget bitmap size, T1c, #164, realme RMX3997, Android 16)
The launcher may refuse an update whose bitmaps pass 1.5 times the screen's pixels ("exceeds maximum bitmap memory usage"). An analog clock resized to the realme's largest size (312×534 dp: a 666k-pixel cloth and a 836k-pixel dial and hands, composed for all 11 launcher sizes) showed normally (user-confirmed) and the log had no such error, so no bitmap budget was added. Check again on the Samsung and Pixel launchers and on a tablet.

## Device check (backup and restore, T1, #168, realme RMX3997, Android 16)
- The launcher-side id remap needs a new-phone restore (Android sends `onRestored` only when a launcher restores its home screen); it cannot be triggered on one phone, so it is covered by `RestoreFlowTest` only.
- App-data restore: the user ran "Back up now" (our package was listed with a fresh backup time), then the app was uninstalled and reinstalled with `adb install`. Android did not restore: `restoreAtInstall ... restoreSet=0`, "Finishing install immediately" (restore at install needs a Play install). A manual `bmgr restore <token> com.widgets.widgetsapp` then ran but restored nothing: the Google transport logged "Skipping app with no doc url or kv pairs", so "Back up now" had not uploaded the app's data (a debug build installed with adb). Recheck with the closed-test Play install (R1b; user decision).

## Known limits
- Bake time (PLAN_02 exit 4, met by user decision, #111): the engine bakes a 4x2 in 42.6 ms, but a 4x5 takes 157 ms, and bakes in the widget process ran 3–5 times slower while the launcher was in front (460×528: 282.5 ms). The placeholder shows first. Follow-up #110 (v0.9).
- Removing all 8 widgets one by one on the realme ran `WidgetLifecycleWorker` with SUCCESS for each, then `ACTION_APPWIDGET_DISABLED` after the last.
- realme: in P1b removed widgets were not released and WorkManager was blocked after a swipe; in the v0.5 checks both worked (#81). Watch for a repeat on other realme UI versions.
- A new or resized widget shows the cached or fallback cloth for 500 ms before its bake (#102). During that wait the renderer decodes the bake's texture tiles (#120). A resize also starts with a size burst (15 steps in 1.3 s on the realme); when one step holds longer than 500 ms, that size is baked once and thrown away (624×1068, 542.8 ms in the resize check).
- The quick-pick has only the free presets; Pro presets come with the entitlement work. There is no reconfigure entry yet.
- One dial only (prototype dial 0, slim hands); the prototype's other dials and bold hands are not built. No text on the cloth yet.
- Rotation (#113): the realme launcher keeps the home screen in portrait. With auto-rotate on, the screen turned only while the app was in front; when the launcher came to the front it forced portrait (`SCREEN_ORIENTATION_NOSENSOR`), and no landscape size reached any widget. In the same session a resize to 230×264 dp baked 460×528 px in 180 ms (one 624×1068 bake of 541 ms wasted by the resize burst), and removing the 3 widgets cleaned up each one.
- Not checked on a device: quick-pick, restore, the landscape size (needs a launcher that rotates: Samsung with home screen rotation on, or a Pixel), and launchers other than the realme. Moved to v0.9 by user decision (#115); v0.5 exit 1 was accepted on the realme alone.
- `liveIds` covers `ClockAnalogProvider` only; each new provider must be added there.
