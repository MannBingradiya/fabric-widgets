---
name: feature-feature
description: How the app screens in :feature and the design tokens in :core-design work (AppShell bottom bar or side rail, Settings with its DataStore settings in :core-data, Licences list, SettingsTheme and the four Linen/Denim token sets). Home, Explore and Favourites on the widget registry and the user's library (favourites, saved presets). Detail/Customise with its −/+ steppers and live preview. Use when adding or changing an app screen, a tab or route, a setting, a licence notice or a theme colour, or when a feature, core-design, settings or library test fails.
---

# feature (app screens) and core-design (tokens)

Source of truth: `docs/features/feature.md`. Read it before changing anything here.

## Key files
- `core-design/src/main/java/com/widgets/widgetsapp/core/design/` — `AppTokens.kt` (four sets), `FabricAppTheme.kt`
- `core-data/src/main/java/com/widgets/widgetsapp/core/data/settings/` — `AppSettings.kt`, `DataStoreSettingsRepository.kt`, `SettingsModule.kt`
- `core-data/src/main/java/com/widgets/widgetsapp/core/data/library/` — `LibraryRepository.kt`, `RoomLibraryRepository.kt`, `LibraryModule.kt`
- `feature/src/main/java/com/widgets/widgetsapp/feature/` — `shell/`, `home/`, `explore/`, `favourites/`, `detail/`, `settings/`, `licences/`, `common/`, `theme/SettingsTheme.kt`
- `widgets/src/main/java/com/widgets/widgetsapp/widgets/registry/` — the catalogue the screens list
- `app/src/main/java/com/widgets/widgetsapp/MainActivity.kt` — hosts `AppShell` inside `SettingsTheme`

## Workflows
- New tab or route: add it to `TopLevel` or `Routes`, add a `composable` in `AppShell` and a slot in `ShellScreens` (tests replace the slots), pass the Scaffold padding to the screen.
- New definition on Home or Explore: add it to the registry (`widgets` skill); cards and filters follow. `DetailBackend.preview(definitionId, ...)` and `pin(definitionId, ...)` take the definition, so its preview and pin work once `:widgets` renders it.
- Detail opens over the current tab with `ShellNav.openDetail(id)` or `openPreset(id)`; it reads its arguments from `SavedStateHandle` (`DetailViewModel.ARG_DEFINITION`, `ARG_PRESET`).
- Weather location (#152): `WeatherPlaceRepository` in `core-data`; the Settings route owns the permission launcher and rechecks on resume (`LifecycleResumeEffect`). Never log the city or a place.
- New setting: add a field to `AppSettings`, a key and setter in `DataStoreSettingsRepository` (unknown values fall back to the default), a ViewModel action and a control; test the round trip.
- New texture, font or library: add the ledger row and a `LicenceList` entry in the same PR.
- New fabric control: add a `FabricKnob` with a step and the stored range (never a slider), a label, and a `CustomiseState` test at both limits.
- Pro gates and the Paywall: skill `feature-billing`. Detail opens the Paywall through `onPaywall`; Settings through `onPro`.
- Large screens (T1c): `AppShell` picks the bottom bar or the side rail from the window width (`navStyle`, 600 dp) and caps content at 640 dp (`readableWidth()`); screens never see a wider window. New screens get the `SPLIT_SCREEN` and `WIDE_SHORT` accessibility tests.
- Screens are stateless (`SettingsScreen(settings, notice, actions)`); the route connects the ViewModel. Test screens with `createAndroidComposeRule<ComponentActivity>()` on Robolectric, without Hilt.

## Rules
- Dynamic colour stays off; colours come from `AppTokenSets` through `SettingsTheme`. Keep `AppTokensTest` contrast green.
- Never log the default city, search text, preset names or other user text.
- 48 dp targets, −/+ buttons instead of sliders, edge-to-edge, system back only (STYLE_GUIDE).
- Wording is placeholder copy until reviewed; keep strings in `feature/src/main/res/values/strings.xml`.
