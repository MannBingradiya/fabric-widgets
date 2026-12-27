---
name: feature-core-fabric
description: How :core-fabric works — colour resolution and contrast guard (15 presets, shade clamp, hints, 5.0/4.7/3.2 build gate) and the Fabric Engine (FabricSpec, layers 0-9, shapes, stitches with glyph cache, TileSource and bundled CC0 tiles with their pipeline, FabricRenderer off-thread bake with LRU cache, never-blank fallback). Use when changing colours, the guard, the bake, layers, stitches, tiles or the cache, or when a core-fabric test fails.
---

# core-fabric (colour, contrast, Fabric Engine)

Source of truth: `docs/features/core-fabric.md`. Read it before changing anything here.

## Key files
- `core-fabric/src/main/java/com/widgets/widgetsapp/core/fabric/color/` — `ColorMath.kt`, `FabricPresets.kt`, `ContrastGuard.kt`, `ColorResolver.kt`
- `core-fabric/src/main/java/com/widgets/widgetsapp/core/fabric/engine/` — `FabricSpec.kt`, `PatchGeometry.kt`, `StitchGeometry.kt`, `TileSource.kt`, `AssetTileSource.kt`, `ClothLayers.kt`, `StitchPainter.kt`, `FabricEngine.kt`, `StripPlan.kt` (bands and `BakePool`), `TimedBake.kt`, `FabricRenderer.kt`
- Tests: `core-fabric/src/test/java/.../color/` (`ContrastGateTest` is the build gate) and `.../engine/` (Robolectric native graphics)

## Workflows
- Final colours: `ColorResolver.resolve(ColorRequest(preset, appearance, shade, overrides, categoryAccent))`.
- Show a hint when `ResolvedColors.hints` is not empty (a user colour misses its minimum).
- Shade slider limit: use `ResolvedColors.shade`, the value after the per-preset clamp.
- Show a widget: `renderer.placeholder(spec)` first, then `renderer.bake(spec)` (suspends, off the main thread, cached, at most 2 bakes at once, #106). Keep one shared renderer (Hilt singleton) so the limit holds app-wide. `BakeResult.fallback` true means the bake failed; retry later. Draw text with `BakeResult.colors` (guarded against the baked pixels behind the text), not with `ColorResolver.resolve`.

## Rules
- A preset change or a new preset must keep `ContrastGateTest` green at shade 0 and ±30. Never lower a minimum to pass it.
- Goldens (E4): any change to the look fails `FabricGoldenTest`. If the change is wanted, re-record with `./gradlew :core-fabric:testDebugUnitTest "-Pgolden.record"`, look at the new PNGs, and commit them with the change and the reason. Never re-record to hide an unexplained difference. `GoldenImage` is in `src/testFixtures/` and shared with `:widgets`; a change to its tolerance affects both suites.
- Text area for contrast: patch inset `PatchGeometry.TEXT_INSET_DP` (24 dp). Widgets keep text inside it.
- The guard moves lightness only (02 §6). Do not change hue or chroma, and never change a user-chosen colour. The one exception (#143): when lightness alone cannot reach the minimum, the guard drops the chroma and moves the neutral grey instead.
- Palette values come from the prototype; record any change and the reason in the feature doc.
- `ColorMath`, `StitchGeometry` and layer code are hot paths: no logging there; the bake logs once.
- Layer order is fixed (01 §6). Never return a blank bitmap: every failure path ends in `fallback`.
- Tiles: change `scripts/tiles/manifest.json`, run `python scripts/tiles/build_tiles.py`, then `--check`; tiles must be seamless (the per-instance offset shows repeat edges); every tile needs a Verified ledger row.
- Before a wait for a bake that is not cached, call `renderer.prefetch(spec)` so the tiles decode during the wait (#120). A `TileSource` must decode each tile once even when asked from several threads.
- Large bakes draw in up to 4 bands on the shared 4-thread `BakePool` (#110). Layer code must stay thread-safe and position-independent: draw in patch coordinates only, never read the bitmap size or the band. Shared caches (tiles, glyphs) must be thread-safe.
- Device timing: debug-only `adb shell am start -n com.widgets.widgetsapp/.bench.BakeBenchActivity`, logs `bench ` lines with phase times (#108), with one band and with bands; `--el delay_ms 3000` measures as a background process (#110); every bake log line also ends with its phases. Check the phone has no call or other app in front first.
