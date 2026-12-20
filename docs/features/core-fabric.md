# core-fabric: colour, contrast guard and Fabric Engine

## Purpose
Turns a fabric preset, appearance, shade and user colours into the final colours a widget draws with, and makes sure text and accents stay readable (01 §6, 02 §6). Colour and guard built in v0.5 E2 (#68). The Fabric Engine (bake, layers, stitches, cache, fallback) built in v0.5 E1 (#70). Releasable texture tiles come with E3.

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
- `ensure(color, background, role)`: if the WCAG contrast is under the minimum, move only the OKLCH lightness toward black or white (binary search, 24 steps). Choose the direction that needs the smaller change; hue and chroma stay, and out-of-gamut values are clipped. If neither direction reaches the minimum, return the better extreme with `reached = false` and a `w` log.
- The guard currently measures against the flat base colour. 02 §6 step 1 asks for the average of the baked area behind the text; that comes with the Fabric Engine (E1), and the golden test (E4) measures baked pixels.

## Fabric Engine
- `FabricEngine(tiles).bake(spec)`: ARGB bitmap of exactly `widthPx` x `heightPx`. Layers in the fixed 01 §6 order: 0 shadow (prototype box-shadows: 0 9 18 -5 dp at 0.42 and 0 2 3 dp at 0.2, then the patch area cleared), 1 base with background opacity, 2 soft light, 3 soft shade, 4 fold (700 dp, soft light), 5 warp (366wz x 183wz dp, soft light), 6 weave (366wz dp, overlay at t, x1.25 in Dark), 7 thread gaps (multiply at 0.24t), 8 edge lines, 9 stitches. Everything inside the shadow is clipped to the shape. Widget alpha (layer 10) is left to the host.
- Layer order follows 01 §6. The prototype CSS (and the S6 spike) draws fold and warp under the two radial gradients; 01 §6 puts them above. Pixel difference to the prototype is measured by the E4 golden tests.
- Shapes: rounded rect (corner radius, capped at half the short side), pill, circle (square, centred), arch (prototype `999px 999px 24px 24px`, scaled down the CSS way).
- Stitches: Running, Topstitch, Blanket; None and background opacity 0.3 or less draw none. Thread and cast shadow are cached as glyph bitmaps per (kind, length in 0.5 dp steps, thickness, twist, colour, density), at most 256.
- Texture layers 4 to 7 are skipped when `TileSource` returns null. Until E3 the app has no releasable tiles. **E3 requirement:** every tile must be seamless, because the per-instance offset puts tile repeat edges inside the widget. The prototype fold map is not seamless (hard lines show in E1 device bakes).
- `fallback(spec)`: solid base in the shape with a one-line hem (1.2 dp, thread colour, 6 dp inset), never blank, even for size 0 or opacity 0 (shown at 0.35 at least). Does not throw.
- `FabricRenderer(engine, maxBytes, dispatcher)`: `bake(spec)` suspends, runs on `Dispatchers.Default`, caches by `bakeKey` in an `LruCache` sized in bytes (default one eighth of the heap). A failed bake (`IllegalArgumentException`, `OutOfMemoryError`) logs `e`, returns the fallback with `fallback = true`, and is not cached. `cached(spec)`, `placeholder(spec)` (cached bake or fallback, for the first frame), `clear()`.

## Bake timing (E1, preliminary)
realme RMX3997, Android 16, density 2, 4x2 (672 x 352 px), all layers with the prototype tiles (debug spike, `S6BakeActivity --ez e1 true`). Measured while a video call ran on the phone, so CPU was shared; to be measured again.
- Running stitch: Charcoal 79–110 ms, Indigo 88–102 ms, Ivory 179–217 ms (first bake of a process up to 570 ms, tile load and JIT).
- Topstitch 108–192 ms, Blanket 92–186 ms.
- Cache hit 1.6–8 ms (key building resolves colours).
- The 100 ms budget (02 §9) is not met on every preset yet. Bakes run off the main thread and are cached, so a slow bake delays the first frame (the fallback shows) but cannot block the UI.

## Tests
`./gradlew :core-fabric:testDebugUnitTest` (JUnit 4, 57 tests):
- `FabricEngineTest`, `FabricRendererTest` (Robolectric 4.18.1, SDK 36, `GraphicsMode.NATIVE`; runs on Windows): exact size, clipped corners for every shape, shadow below, base colour at the centre without tiles, every stitch style changes the stitch line, low opacity drops stitches, tiles requested in order and moved per instance, fallback never blank, ink readable on baked pixels for all 30 cases (at least 0.9 x 5.0; the full golden test is E4), cache hit, eviction by bytes, failed bake not cached, glyph cache LRU.
- `StitchGeometryTest` (prototype values from S6), `PatchGeometryTest`.
- `ContrastGateTest`: the build gate. Every preset × appearance reaches 5.0 / 4.7 / 3.2, also at full shade (±30, after the clamp). It also pins the 18-of-30 audit and the 30-case count.
- `ContrastGuardTest`, `ColorResolverTest`, `ColorMathTest`: the guard, resolution order, overrides and hints, category accent, shade clamp, and the colour math (OKLCH round trip, prototype `mix` rounding).

## Known limits
- No releasable tiles until E3; tiles must be seamless (see above).
- Bake time is over the 100 ms budget for some presets; re-measure without load, then optimise (for example cache the textured cloth per preset and size, without stitches).
- Average-behind-text sampling (02 §6 step 1) waits for E1.
- The per-category accent table (03 §5) is still [Source needed]; `categoryAccent` is an input with no registry yet.
- Logging: `resolve`, `ensure` and each bake log once at `d`; fallbacks log `w`; failed bakes log `e`. `ColorMath`, `StitchGeometry` and the layer functions are hot paths and do not log (docs/logging.md §2).
