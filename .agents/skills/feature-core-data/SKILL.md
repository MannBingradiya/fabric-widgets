---
name: feature-core-data
description: How the on-device Room database in :core-data works (7 tables, DAOs, WidgetRepository transactions, pin-flow claim, onDeleted/onRestored/reconcile, ConfigMigrator, exported schema v1, Robolectric tests). Use when reading or writing widget instances, configs, pending placements, favourites, presets or weather cache, when changing the schema, or when a core-data test or coverage check fails.
---

# core-data (Room)

Source of truth: `docs/features/core-data.md`. Read it before changing anything here.

## Key files
- `core-data/src/main/java/com/widgets/widgetsapp/core/data/db/` — `Entities.kt`, `Daos.kt`, `FabricDatabase.kt`, `DatabaseModule.kt`
- `core-data/src/main/java/com/widgets/widgetsapp/core/data/repo/WidgetRepository.kt`
- `core-data/src/main/java/com/widgets/widgetsapp/core/data/repo/WeatherRepository.kt` — MET Norway weather with MET's cache rules (#150); see `feature-core-network`
- `core-data/src/main/java/com/widgets/widgetsapp/core/data/weather/` — `WeatherPlaces` (city or coarse device place, rounded, in DataStore), `PlaceLookup` (platform geocoder and location), `CityList` (bundled GeoNames list as the fallback city lookup, #156; never log the query), `WeatherModule` (#152)
- `core-data/src/main/java/com/widgets/widgetsapp/core/data/config/` — `WidgetConfig.kt`, `ConfigMigrator.kt`
- `core-data/src/main/java/com/widgets/widgetsapp/core/data/library/` — `LibraryRepository` (favourites, saved presets) for the app screens
- `core-data/src/main/java/com/widgets/widgetsapp/core/data/billing/` — cached Pro state and the store interface (#160); skill `feature-billing`
- `core-data/schemas/.../FabricDatabase/1.json` — committed schema v1
- Tests: `core-data/src/test/...` (Robolectric, SDK 36, in-memory DB)

## Workflows
- Pin flow: `savePending` → `requestPinAppWidget` → `createFromPending` (callback or `ConfigureActivity`; idempotent; null = quick-pick) → `createFromChoice` for quick-pick.
- Remove: `onDeleted(ids)` returns file paths to delete.
- Restore: `onRestored(old, new)`, then `reconcile(liveIds)`; later `purgeOrphans(before)`. `reconcile` must not touch rows already ORPHANED (#148): their `updatedAt` is when they were orphaned, and the daily purge reads it.
- Read config: `ConfigMigrator.upgrade(raw, version)`.

## Rules
- Schema change: bump `version`, add a migration and a `MigrationTestHelper` test, commit the new schema JSON. Never use destructive fallback.
- Multi-step writes go through `WidgetRepository` (one `immediateTransaction`).
- Tests: `./gradlew :core-data:testDebugUnitTest`; coverage counts Robolectric tests only with `isIncludeNoLocationClasses = true` (already set).
