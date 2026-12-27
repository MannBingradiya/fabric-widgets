# core-fabric: colour, contrast guard and Fabric Engine

## Purpose
Turns a fabric preset, appearance, shade and user colours into the final colours a widget draws with, and makes sure text and accents stay readable (01 §6, 02 §6). Colour and guard built in v0.5 E2 (#68). The Fabric Engine (bake, layers, stitches, cache, fallback) built in v0.5 E1 (#70). Texture tiles and their pipeline built in v0.5 E3 (#72).

## Module and key files
Module `:core-fabric`. Package `...core.fabric.color` is pure Kotlin (JVM tests). Package `...core.fabric.engine` draws with `android.graphics` (Robolectric native-graphics tests), except `StitchGeometry`, `PatchGeometry` and `FabricSpec`, which are pure.
- `ColorMath.kt`: `0xRRGGBB` parse and format, prototype-style `mix`, WCAG luminance and contrast, OKLCH conversion, `withLightness`.
- `FabricPresets.kt`: `Material`, `Appearance`, `PresetColors`, `FabricPreset`, and the 15 presets (`FabricPresets.ALL`, `byKey`, `forMaterial`).
- `ContrastGuard.kt`: `ContrastRole` (minimums 5.0 / 4.7 / 3.2), `ensure` (the `ensureContrast` step), `canReach`.
- `ColorResolver.kt`: `ColorRequest`, `ColorOverrides`, `ResolvedColors`, `resolve`.

Engine files (`engine/`):
- `FabricSpec.kt`: `FabricSpec` (colour request, size in px, density, instance id, stitch, shape, corner radius, t / w / z, background opacity, shadow), `normalized()` range clamp, `drawsStitches`, `bakeKey`; `StitchStyle`, `PatchShape`, `BakeKey`, `FabricParams`.
- `PatchGeometry.kt`: patch rect inside the bitmap (12 dp shadow margin, at most a quarter of the short side), radii per shape, per-instance offset (FNV-1a of the instance id, 0 to 420 dp).
- `StitchGeometry.kt`: prototype `rnd`, `rrAt`, stitch loop (ported from spike S6, same test values), extended to separate top and bottom radii for the arch.
- `TileSource.kt`: `TileSource` interface (`NONE` = no tiles) and `TileNames` (`fold`, `warp`, `linen-<key>`, `denim-raw`, `denim-wash`).
- `AssetTileSource.kt`: loads the bundled tiles (`assets/tiles/*.webp`) lazily, once per file; maps engine names to files (`fileFor`).
- `ClothLayers.kt`: layers 0 to 8. `StitchPainter.kt`: layer 9 with a glyph cache. `FabricEngine.kt`: `bake`, `fallback`. `FabricRenderer.kt`: async bake plus LRU cache.

## Preset palette
10 Linen (Ivory, Oatmeal, Sand, Pearl, Sage, Rose, Mist, Cocoa, Terracotta, Charcoal) and 5 Denim (Indigo, Washed, Slate, Midnight, Ecru), each with Light and Dark base, ink and accent. Free: Ivory, Oatmeal, Charcoal, Indigo, Midnight (03 §6).
- Source: the prototype's `LP`/`DP` tables in `docs/knowledge/Prototype/`. 02 §3 marks the values [Source needed]. The prototype values reproduce the audit in 01 D8 and 02 §6 exactly: 18 of 30 secondary-text cases fail 4.5 without the guard. `ContrastGateTest` checks this.
- One change from the prototype (user decision): Slate Light base `#61758b` becomes `#5d7085` (4% toward black). On the original no text colour reaches 5.0 (white 4.75, black 4.43). At 3% the cream ink kept by the guard still reaches only 4.99.

## Resolution order
1. Preset base, ink and accent for the appearance. A Linen widget's category accent (03 §5) replaces the preset accent; in Dark it is first mixed 25% toward white. Denim ignores it, as in the prototype.
2. Shade: base mixed toward white (positive) or black (negative) by up to 30%. Then the **per-preset clamp** (user decision): the shade steps back toward 0 until the guard can reach every minimum for the default colours. A `w` log is written when this happens. Clamped at full shade: Washed Light, Cocoa Dark, Slate Dark and Ecru Dark (about 24–27%). `ResolvedColors.shade` is the shade actually applied; the UI slider can use it as its limit.
3. User overrides (ink, secondary ink, accent, thread).
4. Secondary text = ink mixed 30% toward base, unless the user set one.
5. Guard. Default colours are moved; user colours are kept, and their role goes into `ResolvedColors.hints` for a non-blocking hint (02 §6 step 4).
6. Thread: user thread, else the accent for Denim, else the accent mixed 30% toward ink for Linen.

## Guard
- `ensure(color, background, role)`: if the WCAG contrast is under the minimum, move only the OKLCH lightness toward black or white (binary search, 24 steps). Choose the direction that needs the smaller change; hue and chroma stay, and out-of-gamut values are clipped. If neither direction reaches the minimum, drop the chroma and search again from the neutral grey of the same lightness (#143: Ivory Dark ink on the vertical calendar's lighter cloth topped out at 4.97). If that also fails, return the better extreme with `reached = false` and a `w` log. `canReach` counts the neutral fallback too.
- `resolve` guards against the flat base colour. After a bake, `FabricRenderer` measures the average baked colour behind the text (`FabricEngine.textBackground`: the patch inset by `PatchGeometry.TEXT_INSET_DP` = 24 dp, inside the stitch line) and runs the guard again with `ColorResolver.forBackground` (02 §6 step 1). Defaults move; user colours stay and are flagged. Base and thread stay, because the bake used them. `BakeResult.colors` holds the final text colours, cached with the bitmap; the fallback uses the flat resolve (its base is solid).
- Why (#75): texture, soft shade and stitches change the area behind the text. Against the flat base, 7 of 12 E4 golden bakes missed a minimum on baked pixels (worst `ivory_blanket` secondary 4.23, accent 2.80). Primary text passed everywhere.

## Fabric Engine
- `FabricEngine(tiles).bake(spec)`: ARGB bitmap of exactly `widthPx` x `heightPx`. Layers in the fixed 01 §6 order: 0 shadow (prototype box-shadows: 0 9 18 -5 dp at 0.42 and 0 2 3 dp at 0.2, then the patch area cleared), 1 base with background opacity, 2 soft light, 3 soft shade, 4 fold (700 dp, soft light), 5 warp (366wz x 183wz dp, soft light), 6 weave (366wz dp, overlay at t, x1.25 in Dark), 7 thread gaps (multiply at 0.24t), 8 edge lines, 9 stitches. Everything inside the shadow is clipped to the shape. Widget alpha (layer 10) is left to the host.
- Layer order follows 01 §6. The prototype CSS (and the S6 spike) draws fold and warp under the two radial gradients; 01 §6 puts them above. The one-time prototype comparison is in "Golden tests (E4)".
- Shapes: rounded rect (corner radius, capped at half the short side), pill, circle (square, centred), arch (prototype `999px 999px 24px 24px`, scaled down the CSS way).
- Stitches: Running, Topstitch, Blanket; None and background opacity 0.3 or less draw none. Thread and cast shadow are cached as glyph bitmaps per (kind, length in 0.5 dp steps, thickness, twist, colour, density), at most 256.
- Texture layers 4 to 7 are skipped when `TileSource` returns null. Every tile must be seamless, because the per-instance offset puts tile repeat edges inside the widget (the prototype fold map was not, and showed hard lines in E1 device bakes).

## Texture tiles (E3)
Bundled in `core-fabric/src/main/assets/tiles/` (about 3.1 MB), 8-bit grayscale lossless WebP, mean 0.5:
| File | Engine names | Source | Amplitude (std) | Size |
|---|---|---|---|---|
| `linen.webp` | `linen-<key>` except Ivory, Pearl | Poly Haven `rough_linen` (CC0) | 0.15 | 1024² |
| `linen-bright.webp` | `linen-ivory`, `linen-pearl` | same | 0.17 | 1024² |
| `denim-raw.webp` | `denim-raw` (Indigo, Slate, Midnight) | Poly Haven `denim_fabric_03` (CC0) | 0.15 | 1024² |
| `denim-wash.webp` | `denim-wash` (Washed, Ecru) | Poly Haven `denim_fabric_04` (CC0) | 0.12 | 1024² |
| `fold.webp` | `fold` | generated (own work) | 0.16 | 1024² |
| `warp.webp` | `warp` | generated (own work) | 0.075 | 1024 x 512 (2:1, shown 366wz x 183wz dp) |

"Amplitude" is the standard deviation around 0.5; the prototype tiles measure exactly 0.15 / 0.17 / 0.12 / 0.16 / 0.075, so this is how 02 §7 is read. All 10 Linen presets share one CC0 linen until own photos give one tile per preset (user decision).

Pipeline `scripts/tiles/build_tiles.py` (Pillow, numpy; run locally from the repo root):
1. Download each source once into `build/tile-sources/` (not committed); the manifest pins URL and SHA-256 (`scripts/tiles/manifest.json`).
2. Measure the weave period (strongest FFT peak) on a 2048 px centre probe; `period_px` in the manifest overrides it when the FFT locks onto fibre noise (`denim_fabric_04`: measured 13.3 px, the twill is 33.9 px like `denim_fabric_03`).
3. Centre crop sized so the period becomes 14 px at 1024; resample (Lanczos) to 1024 + 28 px.
4. 28 px seamless edge blend, variance-preserving (a plain cross-fade leaves a flat band at the seam).
5. Subtract a 26 px Gaussian blur, done circularly (FFT) so the tile stays seamless.
6. Normalise to mean 0.5 and the target amplitude; write lossless WebP.
Fold: broad swells plus long, mostly diagonal ridges (integer-frequency waves, so it wraps exactly), blurred. Warp: vertical bands with slow variation and fine grain. Their distributions match the prototype maps (fold 2nd–98th percentile 0.18–0.79 vs 0.19–0.81).
- Rebuild: `python scripts/tiles/build_tiles.py`. Check the committed files are reproducible: `--check`. Pipeline tests: `python -m unittest discover -s scripts/tiles` (needs Pillow and numpy, so not in CI; CI checks the committed tiles through `AssetTileSourceTest`).
- Licences: one row per tile in `docs/licences/LICENCE_LEDGER.md` (Verified). New tiles need a row before they ship.
- `fallback(spec)`: solid base in the shape with a one-line hem (1.2 dp, thread colour, 6 dp inset), never blank, even for size 0 or opacity 0 (shown at 0.35 at least). Does not throw.
- `FabricRenderer(engine, maxBytes, dispatcher, maxParallel)`: `bake(spec)` suspends, runs on `Dispatchers.Default`, at most `maxParallel` bakes at once (default 2, a coroutine `Semaphore`, #106; on the realme 4 parallel start-up bakes took 268–304 ms each against 21–43 ms for one), re-checks the cache after waiting for a slot so the same spec is baked once, caches by `bakeKey` in an `LruCache` sized in bytes (default one eighth of the heap). A failed bake (`IllegalArgumentException`, `OutOfMemoryError`) logs `e`, returns the fallback with `fallback = true`, and is not cached. `cached(spec)`, `placeholder(spec)` (cached bake or fallback, for the first frame), `evict(instanceId)` (a removed widget's bakes), `clear()`.

## Bake timing (#108)
`FabricEngine.bakeTimed` times each phase; the single bake log line ends with them (`bitmap, shadow, base, light, fold, warp, weave, edges, stitches`), and `FabricRenderer` logs the colour guard on baked pixels at verbose level. Debug-only benchmark: `adb shell am start -n com.widgets.widgetsapp/.bench.BakeBenchActivity` (in `app/src/debug`, not in release builds) bakes 2x2, 4x2, 3x3 and 4x5 sizes, Ivory and Indigo Dark with running stitch, 6 runs each (the first is a warm-up), one at a time, and logs `bench …` lines.

realme RMX3997, Android 16, density 2, app in the foreground, shipped tiles, medians:

| Size | Total | weave | warp | fold | light | shadow | stitches |
|---|---|---|---|---|---|---|---|
| 2x2, 292×292 | 22 ms | 5.8 | 3.0 | 2.9 | 2.2 | 2.5 | 3.5 |
| 4x2, 624×292 | 42.6 ms | 12.7 | 6.8 | 6.6 | 5.0 | 4.7 | 5.3 |
| 3x3, 460×528 | 58 ms | 17.7 | 9.6 | 9.3 | 7.0 | 6.7 | 6.4 |
| 4x5, 624×1068 | 157 ms | 51.1 | 27.8 | 27.0 | 20.3 | 17.7 | 11.3 |

- The 100 ms budget for a 4x2 (02 §9, PLAN_02) is met; only very large sizes (4x5) miss it. Cost grows with the pixel count; the weave layer is about a third of every bake, fold and warp together another third. Bitmap, base and edges stay near 1 ms.
- Widget bakes measured in the widget process ran 3–5 times slower while the launcher was in front (460×528: 282.5 ms against 58 ms; 2x2: up to 203 ms), and matched the benchmark while the app was in front (2x2: 22–31 ms). Likely the realme runs background processes on slower cores; not proven. A bake runs off the main thread and the placeholder shows first, so this delays the cloth, not the UI.
- Earlier E1 numbers (79–217 ms for a 4x2) were taken during a video call and are replaced by these.

## Bakes in bands (#110)
- Cause of the slow widget bakes: on the realme, a process in the background CPU set may only use cores 0–3 (all 2.0 GHz; the 2.4 GHz cores are 6–7), and a bake used one thread. The widget process was in `cpuset:/background` during the checks.
- `FabricEngine` splits bakes of `StripPlan.MIN_PIXELS` (120,000) px or more into up to 4 horizontal bands (`strips`, default 4; band tops are multiples of 8 so dithering lines up). Each band draws every layer on its own bitmap with the canvas moved up, on the shared 4-thread `BakePool` (the first band on the calling thread), then the bands are copied into one bitmap. Smaller bakes (2x2) stay on one thread. The bake log line shows the band count; for a banded bake the phases are the slowest band per phase plus `join`, and the total is the wall time.
- Look: band bakes match one-thread bakes within the golden tolerance for all 12 golden cases plus a 4x5 rounded rectangle and circle (largest mean difference 0.006 of 255); the golden references did not change.
- The colour guard reads every 4th pixel in each direction (`SAMPLE_STRIDE`); the average stays within 1 step per channel of the full read on the golden bakes.
- realme, benchmark medians (Ivory and Indigo Dark, running stitch), one band against bands:

| Size | Foreground | Background (cores 0–3) |
|---|---|---|
| 2x2, 292×292 (not split) | 28–37 ms | 57 ms |
| 4x2, 624×292 | 45–47 to 24 ms | 121 to 53 ms |
| 3x3, 460×528 | 58–61 to 27–29 ms | 165–167 to 58–62 ms |
| 4x5, 624×1068 | 156 to 69 ms | 448–452 to 144–156 ms |

- Real widget in the background CPU set: a resize to 3x3 baked 460×528 in 59.8 ms (282.5 ms before); the resize burst wasted one 624×1068 bake of 214 ms (541 ms before). The benchmark's background run closes its activity first (`--el delay_ms 3000`).
- Still over 100 ms: 4x5 in the background (about 150 ms). The shadow phase does not shrink with bands, because each band blurs the whole outline.

## Tile prefetch (#120)
- The slow first bakes after a process start (137–209 ms for a 2x2) were tile decoding inside the bake: the first use of each 1024×1024 WebP showed in the phases (fold 46, warp 36, weave 85–89 ms; later 8, 10 and 20 ms).
- `FabricRenderer.prefetch(spec)` (calls `FabricEngine.prefetch`) starts decoding the spec's tiles (fold, warp, its weave) on `BakePool` and returns at once. The `clock-an0` widget calls it for a bake that is not cached, before the 500 ms settle wait. Only tiles the bake would load anyway are decoded, so memory does not change.
- `AssetTileSource` keeps one `Lazy` per file: callers that ask while a file is decoding wait for that decode instead of starting another.
- realme benchmark, first 2x2 bake with a fresh tile source (`bench cold tiles`): 66.6–67.5 ms without prefetch, 22.0–22.4 ms with prefetch and the wait (two runs, foreground; three attempts at a background run were cut short because the phone was in use). Widget cold start after an install, app in front: first 2x2 bakes 41–62 ms and a 3x3 79 ms in one run, 47–121 ms and 158 ms in the next, while the debug screen baked previews and the tiles decoded at the same time.
- The band threshold is a setting (`FabricEngine(bandMinPixels = …)`, default `StripPlan.MIN_PIXELS`). Splitting 2x2 too showed no clear gain in the foreground (Ivory 20.5 to 14.2 ms, Indigo 20.0 to 21.6 ms), so 2x2 stays on one thread; the benchmark's `bands all` case (60,000 px) is kept for a background measurement later.

## Golden tests (E4)
- `FabricGoldenTest` bakes Ivory, Charcoal and Indigo × running, topstitch and blanket in Light, plus the three presets in Dark with running stitch. That makes 12 bakes at 624×304 px (4×2 at density 2, the S6 cell size), with the shipped tiles and a fixed instance id per case.
- References: `core-fabric/src/test/resources/golden/<preset>_<style>[_dark].png` (about 3.8 MB). They are our own bakes (decision B), so this is a regression check, not a prototype match. The current look, Dark mottling included, is locked on purpose; a design review that changes it re-records the goldens in the same PR.
- Match: mean absolute difference at most 1.0 per channel (0..255), and at most 0.5% of pixels with a channel off by more than 16. The tolerance covers small rendering drift between Windows and the Linux CI.
- On failure, the expected, actual and diff (×4) images go to `core-fabric/build/reports/golden/`; CI uploads them in `build-test-reports`.
- Re-record on purpose: `./gradlew :core-fabric:testDebugUnitTest "-Pgolden.record"` (quote the flag in PowerShell). Commit the new PNGs with the change that caused them and say why.
- `GoldenImage` lives in `core-fabric/src/testFixtures/` (Gradle test fixtures, #142), so the `:widgets` face goldens (`WidgetGoldenTest`) use the same comparison and tolerance.
- The same 12 bakes also check contrast on baked pixels: text colours after `forBackground` meet 5.0 / 4.7 / 3.2 against `textBackground`.
- One-time prototype comparison (`spike/tools/s6_compare.py`, deleted with `:spike` in #87; information only; output not committed because it contains the prototype tiles). It used the 9 Light cells baked without the shadow margin, because the prototype cell has none.
  - Pixel MAE: mean 29.7 of 255 (S6 was 2.4 with the prototype tiles). Different tiles and per-instance offsets make the grain uncorrelated, so per-pixel difference mostly measures grain.
  - Tone, after a 12 px blur on the interior:
    - Ivory: difference 5.7–8.8, mean colour within 8 levels.
    - Charcoal and Indigo: mean colour within 2–15 levels, but blurred difference 17.6–37.4. Their large fold and streak shapes sit in different places; this is the Dark/Charcoal mottling below.

## Tests
`./gradlew :core-fabric:testDebugUnitTest` (JUnit 4, 89 tests):
- Tile prefetch (#120): `AssetTileSourceTest` decodes a file once when 6 threads ask at the same time; `FabricBandBakeTest` checks that prefetch asks for only the spec's 3 tiles and that a lower band threshold splits a 2x2 and still matches one thread; `StripPlanTest` covers the threshold.
- `FabricBandBakeTest`: band bakes match one-thread bakes (golden cases, 4x5 rounded rectangle and circle); a large bake reports 4 bands, `join` and wall time; strips below 1 rejected; the sampled colour guard stays within 1 step of the full read. `StripPlanTest`: band split, alignment, coverage, pool size. `TimedBakeTest`: phase timer and phase order.
- `FabricGoldenTest`: the 12 golden bakes, contrast on their baked pixels, and the comparison helper (`GoldenImage`) itself (small drift passes; a shift of 6 levels, or a size change, fails).
- `AssetTileSourceTest`: every engine tile name maps to a file that decodes; size, mean 0.5 and amplitude per file; seam ratio under 1.6 on both axes; one decode per file; bakes with real tiles for 5 presets x Light/Dark, with preview PNGs in `core-fabric/build/tile-preview/`.
- `FabricEngineTest`, `FabricRendererTest` (Robolectric 4.18.1, SDK 36, `GraphicsMode.NATIVE`; runs on Windows): exact size, clipped corners for every shape, shadow below, base colour at the centre without tiles, every stitch style changes the stitch line, low opacity drops stitches, tiles requested in order and moved per instance, fallback never blank, ink readable on baked pixels for all 30 cases (at least 0.9 x 5.0; the full golden test is E4), cache hit, eviction by bytes, failed bake not cached, glyph cache LRU, never more bakes at once than the limit (1 and 2), the same spec waiting for a slot baked once, a limit below 1 rejected, default limit 2. `BakeResult.colors` meet 5.0 / 4.7 / 3.2 on the baked pixels for every preset × appearance × running and blanket stitch with the shipped tiles (60 bakes); the fallback uses the flat colours; `textBackground` equals the base without tiles and falls back to the base when there is no text area.
- `StitchGeometryTest` (prototype values from S6), `PatchGeometryTest`.
- `ContrastGateTest`: the build gate. Every preset × appearance reaches 5.0 / 4.7 / 3.2, also at full shade (±30, after the clamp). It also pins the 18-of-30 audit and the 30-case count.
- `ContrastGuardTest`, `ColorResolverTest`, `ColorMathTest`: the guard, resolution order, overrides and hints, the guard against a baked background (`forBackground`), category accent, shade clamp, and the colour math (OKLCH round trip, prototype `mix` rounding).

## Known limits
- One shared CC0 linen for all Linen presets until own photography (one tile per preset).
- Dark presets and Charcoal look strongly mottled with the fold layer at 0.16; the prototype maps give the same. Locked in the E4 goldens as is (user decision); tune in a design review and re-record.
- Bake time: 4x5 in the background CPU set (about 150 ms) is still over the 100 ms budget (#110). The first bakes after a process start were measured with the app in front only (#120).
- The per-category accent table (03 §5) is still [Source needed]; `categoryAccent` is an input; the registry (U1c, #126) has no accent field yet.
- Logging: `resolve`, `ensure` and each bake log once at `d`; fallbacks log `w`; failed bakes log `e`. `ColorMath`, `StitchGeometry` and the layer functions are hot paths and do not log (docs/logging.md §2).
