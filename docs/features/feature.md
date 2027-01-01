# feature: app screens, shell and design tokens

## Purpose
The app's own screens (04_SCREENS_AND_FLOWS): the shell with bottom navigation, Home, Explore, Favourites, Detail/Customise, Settings and Licences, themed from four token sets (Linen/Denim × Light/Dark, STYLE_GUIDE §3). Built in U1a (#122), started before v0.5 exit 5 as an exception (user decision). U1b (#124) added Detail/Customise; U1c (#126) added Home, Explore and Favourites on the widget registry (`:widgets`) and the user's library (`favorite`, `user_preset`).

Wording on these screens is placeholder copy (the 04 copy is [Source needed]); review it before v0.9. The look follows the prototype and `docs/design/STYLE_GUIDE.md` as a reference only.

## Modules and key files
`:core-design` (package `com.widgets.widgetsapp.core.design`):
- `res/font/fraunces.ttf`, `res/font/dm_sans.ttf`: the bundled fonts (D11; W2a #128, W2b #130), used by the widgets for dial numerals and digital clocks; their OFL texts are `core-design/licences/OFL-Fraunces.txt` and `OFL-DMSans.txt`.
- `AppTokens.kt`: `AppTokens` (background, surface, ink, muted, line, accent, on-accent, navigation) and `AppTokenSets` (the four sets, values from the prototype's CSS variables; `of(denim, dark)`).
- `FabricAppTheme.kt`: `FabricAppTheme(denim, dark)`, `colorSchemeOf(tokens, dark)`, `LocalAppTokens`. Dynamic colour is never used.

`:core-data` (package `...core.data.settings`):
- `AppSettings.kt`: `AppSettings` (material, appearance, unit, default city), the enums `ThemeMaterial`, `AppearanceMode`, `TemperatureUnit`, and the `SettingsRepository` interface.
- `DataStoreSettingsRepository.kt`: Preferences DataStore file `app_settings`; unknown stored values fall back to defaults with a `w` log; read failures give defaults; write failures log `e` and throw.
- `SettingsModule.kt`: Hilt bindings (one DataStore per process, the repository).

`:core-data` (package `...core.data.library`):
- `LibraryRepository.kt`: the `LibraryRepository` interface (favourite widget ids and saved presets, both newest first) and `SavedPreset`.
- `RoomLibraryRepository.kt`, `LibraryModule.kt`: the Room implementation over `FavoriteDao` (type WIDGET, target = definition id) and `PresetDao`, bound with Hilt. Preset names are user text and are never logged.

`:feature` (package `com.widgets.widgetsapp.feature`):
- `shell/AppShell.kt`, `shell/TopLevel.kt`, `shell/ShellScreens.kt`, `shell/ShellNav.kt`: Scaffold with a `NavigationBar` (Home, Explore, Favourites, Settings) and a `NavHost`; routes `licences` and `detail/{definitionId}?preset={preset}`. `ShellScreens` holds each destination's content (tests replace it); `ShellNav` is what the tab screens can open (Detail, a preset in Detail, Settings).
- `home/HomeScreen.kt`, `home/HomeViewModel.kt`: the app theme with a link to Settings, featured widgets (registry wave `v0.9`), saved presets.
- `explore/ExploreScreen.kt`, `explore/ExploreViewModel.kt`: search (name or category), category chips, Free/Pro filter (`ExploreQuery`, `TierFilter`), cards.
- `favourites/FavouritesScreen.kt`, `favourites/FavouritesViewModel.kt`: favourite widgets and saved presets (open, remove, delete).
- `common/LibraryParts.kt`: `DefinitionCard` (preview, name, tier and sizes, heart), `PresetRow`, `FavouriteButton`, `ListHeading`.
- `common/CardPreviews.kt`, `common/PreviewFrames.kt`: card previews baked through `DetailBackend` in the first preset of the Settings material; `previewFrame(sizeDp)` gives the bake frame (density, dpi, phone dark theme).
- `settings/SettingsScreen.kt`, `settings/SettingsParts.kt`, `settings/SettingsViewModel.kt`: Settings, stateless screen plus Hilt ViewModel. A unit, city or location change asks `WeatherRefresher` (from `:widgets`) to refresh placed weather widgets (#154).
- `settings/LocationSettings.kt`, `settings/LocationAccess.kt` (#152): the "Use my location" switch and status, the rationale dialog, the permission request, "Open settings" when blocked. `LocationAccess.of(granted, asked, showRationale)` gives `GRANTED`, `ASK` (never asked, or denied once) or `BLOCKED` (asked and Android shows no rationale any more).
- `licences/LicenceList.kt`, `licences/LicencesScreen.kt`: notices built by hand from `docs/licences/LICENCE_LEDGER.md` and the `AGENTS.md` tools table: textures, fonts (`FONTS`, W2a #128), libraries, and data (`DATA`: MET Norway weather, CC BY 4.0 and NLOD 2.0, #154; the GeoNames city list, CC BY 4.0, #156).
- `common/EmptyState.kt`: the shared empty state.
- `detail/CustomiseState.kt`: what the screen has picked (material, preset, appearance, stitch) and the four −/+ values (`FabricKnob`: shade ±5 in −30..30, texture ±0.05 in 0..1, weave ±0.05 in 0.4..1.4, zoom ±0.15 in 0.5..2.4; ranges from `FabricRanges` and `ColorResolver.MAX_SHADE`, so stored values are never clamped on read); `toChoice()` gives the full `FabricChoice`.
  `CustomiseState.from(choice)` reads a saved preset back (unknown values give defaults, numbers are clamped).
- `detail/DetailViewModel.kt`, `detail/DetailBackend.kt`: the definition and optional preset from the route (`SavedStateHandle`), live preview through `PreviewRenderer`, Add to home screen through `PinRequester` (both behind `DetailBackend`, Hilt `ViewModelComponent`), favourite toggle through `LibraryRepository`. For `app_shortcut` (`needsApp`) it keeps the chosen app (`setApp`, the name not logged), passes it to the preview and the pin, and asks for one first (`APP_NEEDED`).
- `detail/DetailScreen.kt`, `detail/DetailParts.kt`: the screen (Back and heart, the definition's name, preview card, material, appearance, preset chips with Pro labels, steppers, reset, stitch, Save preset locked, Add to home screen; an App row for the app shortcut; "Data from MET Norway" under the preview of a weather definition, #154) and a "not available" state for an unknown id.
- `common/AppPicker.kt`: `AppPickerList` (launcher apps by name with their icons, loaded off the main thread; loading and empty states) and `AppPickerDialog`; `:app`'s `AppPickerScreen` uses the list in set-up.
- `paywall/PaywallScreen.kt`, `paywall/PaywallViewModel.kt`, `detail/SavePreset.kt` (#160): the Paywall and the "Name this preset" dialog; see `docs/features/billing.md`.
- `theme/SettingsTheme.kt`: `SettingsTheme(settings)` and `isDark(settings, systemDark)`.
- `res/values/strings.xml`, `res/drawable/ic_nav_*.xml`, `res/drawable/ic_favourite_{on,off}.xml` (own vector drawings, no icon library).

`:app`: `MainActivity` collects `SettingsRepository.settings` and wraps `AppShell()` in `SettingsTheme` (the v0.5 debug screen and `SliceSelection` are deleted). `ConfigureActivity` (quick-pick, and the app picker for an app shortcut) uses the same theme. The template theme (`ui/theme`) is deleted.

## Public entry points
- `AppShell(navController, screens)`: `screens` defaults to the real routes; tests pass stateless content. `Routes.detail(definitionId, presetId)` builds a Detail route.
- `HomeRoute(nav)`, `ExploreRoute(openDetail)`, `FavouritesRoute(nav)`, each with a stateless screen (`HomeScreen`, `ExploreScreen`, `FavouritesScreen`).
- `DetailRoute(onBack, modifier, viewModel)`, `DetailScreen(title, state, preview, baking, notice, favourite, actions)`.
- `LibraryRepository` (favourites and presets) and `WidgetDefinitionRegistry` (`:widgets`), injected with Hilt.
- `SettingsRoute(onLicences, modifier, viewModel)`, `SettingsScreen(settings, notice, actions)`.
- `SettingsRepository.settings` (Flow) and its setters, injected with Hilt.
- `SettingsTheme(settings) { }`, `FabricAppTheme(denim, dark) { }`, `LocalAppTokens.current` for muted text and lines.

## Workflows
1. **Browse:** Home features the `v0.9` definitions; Explore lists the whole registry with search (case-insensitive, name or category), category and Free/Pro filters, and says whether a search or the filters left nothing. Search text is user input: only its length is logged. A tap on a card opens Detail over that tab (the tab stays selected; Back returns to it). The heart on a card, or in Detail, adds or removes a favourite.
2. **Favourites:** favourite widgets (an id the registry no longer has is skipped with a `w` log) and saved presets. The heart removes a favourite; "Delete" removes a preset. A preset opens Detail seeded from its stored `FabricChoice`; presets are fabric looks, so they open on `clock-an0` until more definitions exist (`Routes.PRESET_DEFINITION`). Saving presets is Pro (#160): a Pro user saves a look from Detail; see `docs/features/billing.md`.
3. **Customise and place:** pick material, preset, appearance, stitch; step shade, texture, weave and zoom (a button is disabled at its limit; "Reset fabric" restores the defaults). Each change bakes the preview again; a newer change cancels a bake in progress, and without changes it redraws every 30 s for the hands. The preview's System appearance follows the phone's dark theme, like the widget. "Add to home screen" sends `toChoice()` to `PinRequester` and shows the launcher's answer. Pro (#160, `docs/features/billing.md`): every preset stays selectable for the preview, but "Add to home screen" with a Pro preset, or "Save preset · Pro", opens the Paywall for a Free user. A Pro user names the preset in a dialog and it is saved.
4. **Change theme:** Settings → material or appearance → `SettingsViewModel` → DataStore → `MainActivity` collects the new settings → `SettingsTheme` recomposes with the new token set. System appearance follows `isSystemInDarkTheme()`.
5. **Default city:** typed text is saved on "Save city" or the keyboard's Done; trimmed; empty clears it. Never log the city (`docs/logging.md` §5); the repository logs only whether it is set.
6. **Clear cache:** `FabricRenderer.clear()`; widgets bake again on their next update.
7. **Licences:** Settings → Licences → back (system back or the Back button). When a texture, font or library is added, add it to `LicenceList` with the ledger row; `LicenceListTest` fails when a shipped tile or font has no entry, or a font has no `core-design/licences/OFL-<name without spaces>.txt`.
8. **Tabs:** one copy per tab on the back stack, state saved and restored (`popUpTo(start) { saveState }`, `restoreState`). System back from a tab returns to Home, then leaves the app. Home's "Change in Settings" opens the Settings tab the same way.

Large screens (T1c, #164): `common/LargeScreens.kt`. `AppShell` measures the window with `BoxWithConstraints` (split-screen changes the window, not the screen): from 600 dp wide (`RAIL_FROM_WIDTH`, the Material 3 medium width class: tablets, phone landscape, wide split-screen) the tabs move to a `NavigationRail` on the left and the Scaffold leaves the start inset to the rail; below that they stay in the bottom bar. The `NavHost` is capped at 640 dp (`READABLE_WIDTH`) and centred, so no screen is ever wider than that. Widget set-up (`QuickPickScreen`, `AppPickerScreen`) uses the same cap (`centredReadable()`).

Edge-to-edge: `enableEdgeToEdge()` in the activities, Scaffold insets passed to every screen. Predictive back: targetSdk 36 turns it on by default on Android 16; Navigation Compose animates it. No back overrides, no orientation lock.

## Data and permissions
No new permissions. Room tables `favorite` (type WIDGET) and `user_preset` (read and delete only; no schema change, the DAO gained `PresetDao.byId`). DataStore file `files/datastore/app_settings.preferences_pb` with keys `material`, `appearance`, `temperature_unit`, `default_city` (enum names as strings). The default city is user text; it stays on the device. Weather location (#152, 04 §3): saving the city geocodes it ("City not found" when the geocoder has no match; "City lookup not available right now" when the lookup fails, for example on the realme with Location off). "Use my location" shows the rationale first, then the system dialog for `ACCESS_COARSE_LOCATION`; denied keeps the city; blocked shows "Open settings"; returning to the screen rechecks and turns the switch off when the permission was withdrawn. Only rounded places (1 decimal) are stored, in `WeatherPlaces` (`core-data`). realme check (#152, Android 16): the rationale came first, then the system dialog; denied once, allowed on the second request, and the switch turned on. The fix was "unavailable" because Location was off on the phone. Saving a city crashed the app (the realme system geocoder threw a `NullPointerException`); after the fix, saves show "City lookup not available" and the app keeps running. After the permission was revoked in system settings, the switch was off and no device place was stored (stored state read on the phone). The return-to-app recheck itself was not caught in the log, and is covered by `SettingsViewModelTest`. The "blocked" state did not come up on the phone (allowed on the second request) and is covered by `SettingsRouteTest`.

## Tests
- `core-design`: `AppTokensTest` (set selection, text contrast ≥ 4.5:1 for ink and on-accent, ≥ 3:1 for muted text in all four sets, scheme mapping).
- `core-data`: `DataStoreSettingsRepositoryTest` (defaults, round trip, unknown values, read and write failures; in-memory store because the file store cannot rename its temp file on Windows test machines), `SettingsModuleTest`, `RoomLibraryRepositoryTest` (favourite toggle and order, preset list, read, delete).
- `widgets`: `WidgetDefinitionRegistryTest` (the bundled file, queries, duplicate and broken entries).
- `feature` (Robolectric, Compose UI test): `AppShellTest` (tabs, Settings choices, Licences and back, Detail over its tab, the Paywall over Detail and Settings, Home to Settings, route strings), `HomeViewModelTest`, `HomeScreenTest`, `ExploreViewModelTest` (query rules, filters, favourites, previews), `ExploreScreenTest` (empty search and empty filter), `FavouritesViewModelTest`, `FavouritesScreenTest` (open, remove, delete, empty, loading), `SettingsRouteTest` (saves through the ViewModel, notices, city not found, rationale before the dialog, granted switch on and off, blocked opens system settings), `SettingsViewModelTest` (save, failed write, cache clear, city not found, granted, denied, recheck after a withdrawal), `LocationAccessTest`, `SettingsThemeTest`, `LicenceListTest` (every shipped tile listed), `CustomiseStateTest` (limits, no float drift, reset, invalid picks, full choice, value text, reading a choice back), `DetailViewModelTest` (preview waits for the frame and re-bakes on change, pin results, the Paywall for Free and saving for Pro, preset seeding, unknown id, favourite), `DetailScreenTest` (steppers, disabled at the limit, picks, the Paywall callback, the name dialog, add, header, unknown id), `PaywallTest` (see `docs/features/billing.md`). Fakes: `FakeLibraryRepository`, `FakeDetailBackend`, `FakeSettingsRepository`, `FakeWeatherPlaces`; catalogue fixtures in `common/Fixtures.kt`.

Accessibility and security (T1b, #162): `common/Accessibility.kt` checks that every clickable item has a label TalkBack reads and a 48 dp touch area, each item scrolled into view first (Compose widens small items to 48 dp; the clipped touch bounds include that). It runs on Home, Explore, Favourites, Settings, Licences, Detail, the Paywall and the app picker at normal and 200% text (`FontScale`); `QuickPickScreenTest` in `app` covers widget set-up. Large screens (T1c, #164): `assertAccessible` also fails when an item lies outside the window width. Every screen runs it in a half-height split-screen window (`SPLIT_SCREEN`, 360×400 dp) and in the widest short window a screen can get inside the shell (`WIDE_SHORT`, 640×360 dp). `LargeScreenShellTest` checks the bottom bar at phone and split-screen sizes, and the rail with 640 dp centred content at phone landscape (800×360), tablet (840×1200) and tablet landscape (1280×800), with tabs and Detail still working; `SetupLargeScreenTest` (`app`) does the same for quick-pick. `CleartextTest` (`app`) reads the merged manifest and fails when plain HTTP or a network security config is turned on (Gradle may skip it as up to date after a manifest-only change; run with `--rerun` to check by hand).

## Device check (T1b, realme RMX3997, Android 16, debug build, #162)
Log-verified unless marked:
- Cold start (`am start -W` after a force-stop): the first start after install 2686 ms (apps are compiled on first launch), then 1875, 1867, 1763, 1761 and 1754 ms: median 1763 ms, under the 2.0 s target. A release build would be at least as fast.
- Memory with 9 of our widgets placed (analog, 2 digital, 2 oval, current weather, 2 forecast, battery): total PSS 216 MB with the app in front (Java heap 19 MB, native 57 MB, graphics 31 MB), 160 MB 20 s after going home (graphics 0.6 MB).
- Labels and sizes read with uiautomator on every screen: every clickable item fully on screen is labelled and at least 48 dp; the only short readings were items half hidden behind the bottom bar.
- Predictive back: the back preview showed on Detail, the Paywall, Licences and from the Explore tab (user-confirmed); the log shows the `androidx.navigationevent` back callback.
- 200% system font: every screen looked right (user-confirmed).
- Log scan (save a city, weather Detail, the Paywall): no coordinates, city name, token, email, MET contact or other apps' package names from our code; the geocoder failure's stack trace names only system classes. Release builds plant no log tree.
- TalkBack not run on the device (user decision); the labels are covered by the tests above.
- Widgets added from the realme's own widget list are never bound (no provider call reaches the app); placing from the app works. Same as the v0.5 finding.

## Device check (T1c, realme RMX3997, Android 16, debug build, #164)
The user switched split-screen and rotation by hand; uiautomator dumps of our app only.
- Split-screen (our app in the top half, 360×381 dp window): bottom bar, nothing outside the window; the only short reading was a card cut off by the bottom bar. No crash or error from our code.
- Landscape (802×360 dp): the tabs in a side rail on the left; Detail's content 640 dp wide, centred (50 px each side between the rail and the screen edge); nothing outside the window; tabs and Detail worked.
- No tablet was tested; tablet sizes are covered by the Robolectric tests above.

## Known limits
- Placeholder wording, including the definition names in the registry (prototype names).
- The registry has clocks, calendars, battery widgets and the app shortcut (W3a #134, W3b #136, W3c #138; Explore labels all four), and the Pro filter is always empty. Card previews draw each definition's own dial (W2a, #128) and do not follow the clock.
- Pro can be unlocked only in debug builds (test store) until Play Billing (M1b), so release builds show no saved presets.
- Detail has no font choice (fonts not bundled, D11), no accent or thread colours, no size picker (the preview is a 180 dp square), and nothing is saved between visits.
- Typography is the Material 3 default: fonts wait until they are bundled and in the ledger (D11).
- Privacy policy shows "Not published yet"; About shows only the version.
- Permission status and "Share diagnostics" (#46) are not on Settings yet. The Pro row opens the Paywall (#160).
