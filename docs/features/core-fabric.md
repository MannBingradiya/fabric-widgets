# core-fabric: colour resolution and contrast guard

## Purpose
Turns a fabric preset, appearance, shade and user colours into the final colours a widget draws with, and makes sure text and accents stay readable (01 §6, 02 §6). Built in v0.5 E2 (#68). The Fabric Engine (bake, tiles, cache) is E1 and is not built yet.

## Module and key files
Module `:core-fabric`, package `com.widgets.widgetsapp.core.fabric.color`. Pure Kotlin (no Android types), so all tests run on the JVM.
- `ColorMath.kt`: `0xRRGGBB` parse and format, prototype-style `mix`, WCAG luminance and contrast, OKLCH conversion, `withLightness`.
- `FabricPresets.kt`: `Material`, `Appearance`, `PresetColors`, `FabricPreset`, and the 15 presets (`FabricPresets.ALL`, `byKey`, `forMaterial`).
- `ContrastGuard.kt`: `ContrastRole` (minimums 5.0 / 4.7 / 3.2), `ensure` (the `ensureContrast` step), `canReach`.
- `ColorResolver.kt`: `ColorRequest`, `ColorOverrides`, `ResolvedColors`, `resolve`.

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

## Tests
`./gradlew :core-fabric:testDebugUnitTest` (JUnit 4, 24 tests):
- `ContrastGateTest`: the build gate. Every preset × appearance reaches 5.0 / 4.7 / 3.2, also at full shade (±30, after the clamp). It also pins the 18-of-30 audit and the 30-case count.
- `ContrastGuardTest`, `ColorResolverTest`, `ColorMathTest`: the guard, resolution order, overrides and hints, category accent, shade clamp, and the colour math (OKLCH round trip, prototype `mix` rounding).

## Known limits
- Average-behind-text sampling (02 §6 step 1) waits for E1.
- The per-category accent table (03 §5) is still [Source needed]; `categoryAccent` is an input with no registry yet.
- Logging: `resolve` and `ensure` log at `d`; `ColorMath` is a hot path and does not log (docs/logging.md §2).
