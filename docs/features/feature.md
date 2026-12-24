# feature: app screens, shell and design tokens

## Purpose
The app's own screens (04_SCREENS_AND_FLOWS): the shell with bottom navigation, Detail/Customise, Settings and Licences, themed from four token sets (Linen/Denim × Light/Dark, STYLE_GUIDE §3). Built in U1a (#122), started before v0.5 exit 5 as an exception (user decision). U1b (#124) replaced the Home tab's debug screen with Detail/Customise; U1c builds Home, Explore and Favourites on the registry.

Wording on these screens is placeholder copy (the 04 copy is [Source needed]); review it before v0.9. The look follows the prototype's Settings sheet and `docs/design/STYLE_GUIDE.md` as a reference only.

## Modules and key files
`:core-design` (package `com.widgets.widgetsapp.core.design`):
- `AppTokens.kt`: `AppTokens` (background, surface, ink, muted, line, accent, on-accent, navigation) and `AppTokenSets` (the four sets, values from the prototype's CSS variables; `of(denim, dark)`).
- `FabricAppTheme.kt`: `FabricAppTheme(denim, dark)`, `colorSchemeOf(tokens, dark)`, `LocalAppTokens`. Dynamic colour is never used.

`:core-data` (package `...core.data.settings`):
- `AppSettings.kt`: `AppSettings` (material, appearance, unit, default city), the enums `ThemeMaterial`, `AppearanceMode`, `TemperatureUnit`, and the `SettingsRepository` interface.
- `DataStoreSettingsRepository.kt`: Preferences DataStore file `app_settings`; unknown stored values fall back to defaults with a `w` log; read failures give defaults; write failures log `e` and throw.
- `SettingsModule.kt`: Hilt bindings (one DataStore per process, the repository).

`:feature` (package `com.widgets.widgetsapp.feature`):
- `shell/AppShell.kt`, `shell/TopLevel.kt`: Scaffold with a `NavigationBar` (Home, Explore, Favourites, Settings) and a `NavHost`; route `licences`.
- `settings/SettingsScreen.kt`, `settings/SettingsParts.kt`, `settings/SettingsViewModel.kt`: Settings, stateless screen plus Hilt ViewModel.
- `licences/LicenceList.kt`, `licences/LicencesScreen.kt`: notices built by hand from `docs/licences/LICENCE_LEDGER.md` and the `AGENTS.md` tools table.
- `explore/ExploreScreen.kt`, `favourites/FavouritesScreen.kt`, `common/EmptyState.kt`: empty states until U1c.
- `detail/CustomiseState.kt`: what the screen has picked (material, preset, appearance, stitch) and the four −/+ values (`FabricKnob`: shade ±5 in −30..30, texture ±0.05 in 0..1, weave ±0.05 in 0.4..1.4, zoom ±0.15 in 0.5..2.4; ranges from `FabricRanges` and `ColorResolver.MAX_SHADE`, so stored values are never clamped on read); `toChoice()` gives the full `FabricChoice`.
- `detail/DetailViewModel.kt`, `detail/DetailBackend.kt`: live preview through `PreviewRenderer` and Add to home screen through `PinRequester`, behind the `DetailBackend` interface (Hilt, `ViewModelComponent`).
- `detail/DetailScreen.kt`, `detail/DetailParts.kt`: the screen (preview card, material, appearance, preset chips with Pro labels, steppers, reset, stitch, Save preset locked, Add to home screen).
- `theme/SettingsTheme.kt`: `SettingsTheme(settings)` and `isDark(settings, systemDark)`.
- `res/values/strings.xml`, `res/drawable/ic_nav_*.xml` (own vector drawings, no icon library).

`:app`: `MainActivity` collects `SettingsRepository.settings`, wraps `AppShell` in `SettingsTheme` and passes `DetailRoute` as the Home tab (the v0.5 debug screen and `SliceSelection` are deleted). `ConfigureActivity` (quick-pick) uses the same theme. The template theme (`ui/theme`) is deleted.

## Public entry points
- `AppShell(home, navController, settings)`: `home` is the Home tab content, given the Scaffold padding; `settings` defaults to `SettingsRoute` (tests pass a stateless screen).
- `DetailRoute(modifier, viewModel)`, `DetailScreen(state, preview, baking, notice, actions)`.
- `SettingsRoute(onLicences, modifier, viewModel)`, `SettingsScreen(settings, notice, actions)`.
- `SettingsRepository.settings` (Flow) and its setters, injected with Hilt.
- `SettingsTheme(settings) { }`, `FabricAppTheme(denim, dark) { }`, `LocalAppTokens.current` for muted text and lines.

## Workflows
1. **Customise and place:** pick material, preset, appearance, stitch; step shade, texture, weave and zoom (a button is disabled at its limit; "Reset fabric" restores the defaults). Each change bakes the preview again; a newer change cancels a bake in progress, and without changes it redraws every 30 s for the hands. The preview's System appearance follows the phone's dark theme, like the widget. "Add to home screen" sends `toChoice()` to `PinRequester` and shows the launcher's answer. "Save preset" is Pro and only says so until the paywall (M1). Pro presets stay selectable until billing.
2. **Change theme:** Settings → material or appearance → `SettingsViewModel` → DataStore → `MainActivity` collects the new settings → `SettingsTheme` recomposes with the new token set. System appearance follows `isSystemInDarkTheme()`.
3. **Default city:** typed text is saved on "Save city" or the keyboard's Done; trimmed; empty clears it. Never log the city (`docs/logging.md` §5); the repository logs only whether it is set.
4. **Clear cache:** `FabricRenderer.clear()`; widgets bake again on their next update.
5. **Licences:** Settings → Licences → back (system back or the Back button). When a texture, font or library is added, add it to `LicenceList` with the ledger row; `LicenceListTest` fails when a shipped tile has no entry.
6. **Tabs:** one copy per tab on the back stack, state saved and restored (`popUpTo(start) { saveState }`, `restoreState`). System back from a tab returns to Home, then leaves the app.

Edge-to-edge: `enableEdgeToEdge()` in the activities, Scaffold insets passed to every screen. Predictive back: targetSdk 36 turns it on by default on Android 16; Navigation Compose animates it. No back overrides, no orientation lock.

## Data and permissions
No new permissions. DataStore file `files/datastore/app_settings.preferences_pb` with keys `material`, `appearance`, `temperature_unit`, `default_city` (enum names as strings). The default city is user text; it stays on the device. Location status shows "Not used": `ACCESS_COARSE_LOCATION` is not requested (weather work).

## Tests
- `core-design`: `AppTokensTest` (set selection, text contrast ≥ 4.5:1 for ink and on-accent, ≥ 3:1 for muted text in all four sets, scheme mapping).
- `core-data`: `DataStoreSettingsRepositoryTest` (defaults, round trip, unknown values, read and write failures; in-memory store because the file store cannot rename its temp file on Windows test machines), `SettingsModuleTest`.
- `feature` (Robolectric, Compose UI test): `AppShellTest` (tabs, Settings choices, Licences and back), `SettingsRouteTest` (saves through the ViewModel, notices), `SettingsViewModelTest` (save, failed write, cache clear), `SettingsThemeTest`, `LicenceListTest` (every shipped tile listed), `CustomiseStateTest` (limits, no float drift, reset, invalid picks, full choice, value text), `DetailViewModelTest` (preview waits for the frame and re-bakes on change, pin results, Save preset locked), `DetailScreenTest` (steppers, disabled at the limit, picks, save, add).

## Known limits
- Placeholder wording; Home shows Detail for `clock-an0` until U1c adds Home and Explore; Explore and Favourites are empty until U1c.
- Detail has no font choice (fonts not bundled, D11), no accent or thread colours, no size picker (the preview is a 180 dp square), and nothing is saved between visits.
- Typography is the Material 3 default: fonts wait until they are bundled and in the ledger (D11).
- Privacy policy shows "Not published yet"; About shows only the version.
- Permission status, "Share diagnostics" (#46) and Pro state are not on Settings yet.
