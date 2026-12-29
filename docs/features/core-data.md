# core-data: on-device database

## Purpose
Stores widget instances, their configs, pending placements, instance files, user presets, favourites and weather snapshots in Room (DATABASE_DESIGN §2–4, 01 §8). Built in v0.5 D1 (#66). App settings (material, appearance, unit, default city) live in a Preferences DataStore since U1a (#122); the user's library (favourites, saved presets) is read through `LibraryRepository` since U1c (#126); see `docs/features/feature.md`.

## Module and key files
Module `:core-data`, package `com.widgets.widgetsapp.core.data`.
- `db/Entities.kt`: the 7 Room v1 tables and `InstanceWithConfig`; status, file-kind and favourite-type constants.
- `db/Daos.kt`: `WidgetDao`, `PendingDao`, `FavoriteDao`, `PresetDao`, `WeatherDao`.
- `db/FabricDatabase.kt`: database `fabric.db`, version 1, `exportSchema = true`.
- `db/DatabaseModule.kt`: Hilt bindings (database, DAOs, `TimeSource`, config `Json`).
- `repo/WidgetRepository.kt`: transactional writes; `TimeSource`.
- `settings/`: app settings in DataStore (`AppSettings`, `SettingsRepository`, `DataStoreSettingsRepository`, `SettingsModule`; U1a, #122).
- `library/`: `LibraryRepository` (favourite widget ids and `SavedPreset`s, newest first; set or clear a favourite, read, save and delete a preset; saving is Pro, #160), `RoomLibraryRepository` over `FavoriteDao` and `PresetDao`, `LibraryModule` (Hilt; U1c, #126). Preset names are never logged.
- `billing/` (#160): `ProState`, `ProPurchases`, `EntitlementStore` (its own DataStore file `entitlement`, left out of backups), `ProUnlock`, `BillingModule`; per build type `StoreModule` in `src/debug` (fake store) and `src/release` (never unlocks). See `docs/features/billing.md`.
- `config/WidgetConfig.kt`, `config/ConfigMigrator.kt`: stored config model, read-time upgrade, fabric range clamp (`FabricRanges`).
- `schemas/com.widgets.widgetsapp.core.data.db.FabricDatabase/1.json`: exported schema v1, committed.

## Public entry points
- `WidgetRepository` (inject with Hilt):
  - `savePending(row)`: pin flow step 2 (01 §5); deletes expired pending rows first.
  - `instance(appWidgetId)`: the instance and config, or null before the widget is claimed (render path).
  - `createFromPending(appWidgetId, providerKey, sizeClass)`: claims the newest fresh pending row for the provider and creates instance + config in one transaction. Idempotent per `appWidgetId`. Null means no fresh row: use the quick-pick path. Call it from `ConfigureActivity` and from the pin success callback (S4: some launchers never start `ConfigureActivity`).
  - `createFromChoice(...)`: quick-pick path.
  - `saveConfig(appWidgetId, fabricJson, configJson)`: false when the widget has no row.
  - `onDeleted(ids)`: deletes rows (config and file rows cascade); returns file paths for the caller to delete.
  - `onRestored(old, new)`: remaps ids; safe when an old id equals another widget's new id.
  - `reconcile(liveIds)`: missing ACTIVE widgets become `ORPHANED`; live ones that were orphaned become `ACTIVE` again. Rows already `ORPHANED` keep their time (#148): before that fix every daily run reset it, so `purgeOrphans` could never see an old orphan.
  - `purgeOrphans(before)`: deletes rows orphaned since before that time; returns file paths. `purgeOrphansOlderThan(ageMillis)` uses the repository's clock.
  - `activeIds()`, `purgeExpiredPending()`: for the daily worker.
- `ConfigMigrator.upgrade(raw, storedVersion)`: config JSON to `WidgetConfig` at the current version; unknown keys ignored; `textureIntensity` 0–1, `weaveScale` 0.4–1.4, `zoom` 0.5–2.4 clamped.
- `WeatherRepository` (#150): `weather(RoundedLocation)` returns `WeatherResult(report, fetchedAt, stale)` from MET Norway through `core-network`. Cache rules: no request before the stored `Expires` (at least 30 minutes, 3 hours when missing), then `If-Modified-Since`; `304` renews the stored data; a failure or an unreadable body serves the stored data as stale; nothing stored gives null. `Expires` and `Last-Modified` live inside `weather_snapshot.json`, so the schema is unchanged. `purgeOld()` drops snapshots fetched more than 7 days ago (the daily maintenance calls it, #154). `cached(location)` reads the stored data without a request (the widgets use it at render; stale when past `Expires`). Parsing passes the current time, so the current conditions and the 3 days start from now. Never logs a location.
- `weather/WeatherPlaces.kt` (#152, behind `WeatherPlaceRepository`): the place weather is for (04 §3). `current()` gives the device place when "Use my location" is on and a fix is stored, else the city's place, else null. `saveCity(text)` stores the text (through `SettingsRepository`) and geocodes it: `SAVED`, `NOT_FOUND` (the old place is dropped), `UNAVAILABLE` (the lookup failed: the text is kept, the old place is dropped, a later save tries again) or `CLEARED`. `setUseDevice(on)` stores the switch and takes a fix (off drops the stored fix). `refreshDevice()` takes one fix when on; a withdrawn permission turns the switch off; no fix keeps the last one. `refreshOnStart()` is the same, with storage errors logged and skipped (`MainActivity.onStart`, user decision: refresh each time the app opens). `markAsked()` records that the permission dialog was shown. Only `RoundedLocation` keys are stored, in the settings DataStore (`weather_city_place`, `weather_device_place`, `weather_use_device_location`, `weather_location_asked`). Nothing logs a city or a coordinate.
- `weather/CityList.kt` (#156): `BundledCityGeocoder` on the bundled GeoNames list `assets/cities/cities.tsv.gzip` (about 34,000 places with more than 15,000 people, and capitals; CC BY 4.0; 777 KB). Rows are name, ASCII name, country code, state, latitude and longitude (2 decimals) and population, largest first, so the first match wins. Matching ignores case, accents and punctuation; parts after a comma narrow it to a country code, a country name (English or the phone's language) or a state. The list is read for each lookup and not kept. `FallbackCityGeocoder` asks the phone's geocoder first and the list when it fails or finds nothing; `WeatherModule` binds that pair. A phone failure with no list match is NOT_FOUND ("try a larger nearby city, or use your location"); UNAVAILABLE now means the list itself could not be read. Only "match" or "no match" is logged. The asset ends in `.gzip` because the Android build unpacks `.gz` assets. Rebuild it with `scripts/cities/build_cities.py` (inputs and output SHA-256 in `scripts/cities/manifest.json`; licence ledger, Data).
- `weather/PlaceLookup.kt`: `CityGeocoder` on the platform `Geocoder` (async listener on API 33+, the blocking call below) and `GeocoderUnavailable` (an `IOException`) marks a failed lookup, kept apart from "no match": no geocoder, an error, a timeout, or any exception from the system service. On the realme the system geocoder threw a `NullPointerException` from its side when saving a city (Location off), which crashed the app before this was caught (found in the #152 device check). `DeviceLocator` on `LocationManager` (one `getCurrentLocation` from the fused or network provider, else the last known fix, 15 s timeout). No Play Services library. `LatLon.toString` hides the numbers. `WeatherModule` binds them.
- `LibraryRepository` for favourites and presets (`:feature` screens); DAOs directly for other simple reads (`observeInstanceWithConfig`, weather cache). `PresetDao.byId(id)` reads one preset (a query only; the schema is unchanged).

## Workflows
1. **Pin with a saved choice:** `savePending` → `requestPinAppWidget` → `createFromPending` from the callback or `ConfigureActivity` → render.
2. **Quick-pick:** `createFromPending` returns null → user chooses → `createFromChoice`.
3. **Remove:** `onDeleted` → delete returned files, evict cached bitmaps → cancel the family worker when `countForProvider` is 0.
4. **Restore:** `onRestored`, then `reconcile` (in `WidgetLifecycleWorker`).
5. **Daily maintenance (`MaintenanceWorker` in `:widgets`, #148):** `purgeExpiredPending()`, `reconcile` (skipped when the launcher lists none of our widgets while ACTIVE rows exist), then `purgeOrphansOlderThan(7 days)` (user default; DATABASE_DESIGN proposed one day). `WeatherDao.purgeOlderThan(now - 7 days)` joins with the weather work.

## Data and permissions
`ACCESS_COARSE_LOCATION` (approved; declared in `core-data`'s manifest, #152). It is asked only after the user turns on "Use my location" and reads the rationale, and only used while the app is open. No background location. All times are UTC epoch milliseconds. Config JSON carries `schemaVersion`. The `fabric` object is untyped here (the typed spec lives in `core-fabric`, which `core-data` does not depend on); the clamp key names are a [Proposal] until E1.

## Tests
Robolectric 4.18.1 on the JVM, Android SDK 36, in-memory database:
- `CityListTest` (#156): case, accent and punctuation folding; the largest place wins; country code, country name and state qualifiers; broken rows skipped; a bad header, empty or missing list is unavailable; the shipped asset finds Surat and São Paulo; the fallback order. `scripts/test_build_cities.py` (CI, standard library): admin1 names, sorting, broken lines, repeatable gzip with its header, the manifest.
- `DaoTest`: unique `appWidgetId`, cascade delete of config and files, remap keeps config, expired pending ignored, newest pending wins, purge, favourites unique, presets (incl. `byId`), weather cache. `RoomLibraryRepositoryTest`: favourite toggle and order, presets list, read, delete, save. `ProUnlockTest`, `BillingModuleTest` (#160).
- `WidgetRepositoryTest`: claim consumes the row and is idempotent, no fresh row returns null, quick-pick and save, delete returns paths, restore with overlapping ids, reconcile orphan and revive, the orphan time kept across daily reconciles, purge expired pending, purge orphans.
- `ConfigMigratorTest`: unknown keys, missing optional fields, clamping, newer version, missing migration step.
- `DatabaseModuleTest`: Hilt providers.
- `DataStoreSettingsRepositoryTest`, `SettingsModuleTest`: app settings (#122).
JaCoCo needs `isIncludeNoLocationClasses = true` on the test task to count Robolectric tests (set in `core-data/build.gradle.kts`).

## Known limits
- realme RMX3997 (Android 16): the platform `Geocoder` fails every city lookup with a system `NullPointerException` (`OplusGeocodeRequester`), with Location off (#153) and on (#154). Since #156 the bundled city list finds the place instead. realme check (#156): saving "Surat" logged the phone geocoder failure, then `city list: match` 40 ms later and `weather city saved: SAVED`; the city place was stored and the next weather run had a place. Names in other languages (GeoNames `alternatenames`) are not in the list, and places under 15,000 people are missing.
- Migration tests (`MigrationTestHelper`) start with the first schema change (v2).
- DataStore preferences (DATABASE_DESIGN §3.6): the U1a app settings (`settings/`, #122) and the cached Pro state (`billing/`, #160) are built; other preferences come with their features.
- On a Windows PC, Robolectric's first download of `android-all-instrumented` failed once; the jar was fetched from Maven Central by hand, checked against its SHA-1 and SHA-512, and placed in `~/.m2/repository/org/robolectric/`.
