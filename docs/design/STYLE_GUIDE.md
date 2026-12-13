# Design Style Guide — Fabric Widgets

Goal: widgets that look like real cloth patches sewn onto the phone — calm and readable, in Light and Dark. Sources: `docs/knowledge/01_FINAL_SYSTEM_DESIGN.md` §6–§7, `02_FABRIC_ENGINE_SPEC.md`, `03_WIDGET_CATALOGUE.md`, `04_SCREENS_AND_FLOWS.md`. Items marked **[Source needed]** are missing from the knowledge files.

## 1. Principles
1. **Real material.** Texture, folds, weave, thread gaps and stitches come from the Fabric Engine, never from flat fills or stock gradients.
2. **Calm.** Subtle, zoomed-out texture; soft light; restrained palette. No strong fabric overlay on photographs.
3. **Readable first.** Text always passes the contrast guard (primary 5.0, secondary 4.7, accent graphics 3.2). Restrained texture behind small text; crisp icons.
4. **One light source.** Light comes from the top-left: soft light centred at (22%, 0), stitch light direction (−0.45, −0.89), highlights face the light.
5. **Honest UI.** No fake toggles or invented data. Toggles open settings panels; unavailable data says "unavailable".

## 2. Realism checklist (per widget)
- All layers present, in order: shadow, base, soft light, soft shade, fold lighting, warp streaks, weave, thread gaps, edge lines, stitches.
- Texture intensity 0.9 by default (×1.25 in Dark); weave scale 0.7.
- Stitch style fits the material (Running for Linen, Topstitch for Denim by default). Hand variation, ply twist at 62° (Running, Blanket), cylinder shading and fibre hairlines are visible.
- Soft two-layer blurred shadow in a 6–12 dp margin, never a hard drop shadow.
- 1 dp top highlight and 1 dp bottom line on the edge.
- Light and Dark are separate designs, not an inversion.
- Per-instance offset, so two widgets of the same fabric do not look identical.
- No stitching on ghost icons, at background opacity 0.3 or lower, or with style None.

## 3. Colour
- Linen: 10 presets. Denim: 5 presets. Each has Light and Dark variants (base, ink, accent).
- Free: Ivory, Oatmeal, Charcoal Linen; Indigo, Midnight Denim.
- Preset hex values and the names of the other presets: **[Source needed]**. Per-category accent table: **[Source needed]** (03 §5).
- Shade ±30% toward white or black. Secondary text = ink blended 30% toward base. The guard moves lightness only. User-chosen colours are kept, with a non-blocking hint.
- Thread colour: Denim = accent; Linen = accent blended 30% toward text. Users can pick from 8 swatches **[Source needed: swatch values]**.
- Dynamic colour is off. App tokens come in 4 sets: Linen/Denim × Light/Dark (`core-design`).
- Wallpapers (v1.0.1): soft-focus, made from our own fabric photos, mid-tone for Light and deep for Dark, vignette baked in.

## 4. Typography
Five families: **DM Sans, Fraunces, Jost, Nunito, DM Mono**. Slab is dropped from v1. Each licence must be confirmed in the ledger. Type scale and per-screen usage: **[Source needed]**. Text scales with the system font size. Large decorative numerals may be baked, with a content description. Bundled fonts in `TextClock` depend on spike S3 (fallback: system font).

## 5. Layout and components
- Touch targets at least 48 dp.
- Edge-to-edge with correct insets; predictive back; no orientation lock (API 36).
- Bottom navigation: Home, Explore, Favourites, Settings. Detail/Customise opens from Home or Explore.
- Every screen has loading, empty and error states (04 §2).
- The live preview in Detail uses the same engine call as the widget.
- Widget controls: −/+ buttons (no sliders), no seconds display.
- Patch shapes: rounded rect, pill, circle, arch.
- Spacing grid, gutters, corner radii and component specs: **[Source needed]**.

## 6. Motion
Widgets do not animate except system clock views. Respect reduced motion in the app. Durations and easing: **[Source needed]**.

## 7. Widget sizes
Bake at the exact pixel size (`SizeMode.Exact`) so resizing never blurs the weave. "Small" stitch dimensions apply when the shorter side is under 90 dp; Topstitch uses two rows when the shorter side is 56 dp or more. Size buckets are the fallback if baking is slow (S2). Supported sizes per definition: **[Source needed]**.

## 8. Acceptance checks
- Native render matches prototype exports for 3 presets × 3 stitch styles (S6).
- Contrast guard passes for every preset × appearance, and the golden test measures contrast on baked pixels.
- No blank widget in any failure path.
- Correct on a phone and on tablet/split-screen.
- Every texture, wallpaper and font is in the licence ledger.

## 9. References (look only)
- The HTML prototype (`docs/knowledge/Prototype/`) is a design and parity reference only, not production code. Its textures and wallpapers are not releasable.
- Pinterest and supplied photos are look references only; never ship them.
- Textures: own photography first, CC0 (record the licence) second, procedural denim third.
