# 02 — Fabric Engine and Material Spec (v2, rebuilt from 01 v1.2)

Rebuilt from 01 v1.2 and values reconciled earlier in this project. The original 02 was not available, so every numeric constant is carried from the earlier reconciliation and must be diffed with the original 02 §4 and §6 before coding. Where the original is needed and I did not have it, this file says **[Source needed]** instead of guessing.

## 1. Purpose
One engine bakes the cloth into a bitmap of exact pixel size. The same output serves the in-app preview and the launcher widget.

## 2. Inputs and outputs
Input: `FabricSpec` (material, preset, appearance, shade, user colour overrides, texture intensity t, weave scale w, global zoom z, stitch style and colour, shape, size in px, density, seed). Output: an ARGB bitmap clipped to the shape, with a margin for the shadow.

## 3. Materials
Linen: 10 presets. Denim: 5 presets. Each has separate Light and Dark variants (base, ink, accent). Free tier: Ivory, Oatmeal, Charcoal Linen; Indigo, Midnight Denim. **[Source needed: preset hex values, names of the other 5 Linen and 3 Denim presets, per-category accent table (03 §3).]**

## 4. Layer order (fixed)
See 01 §6 for the table. Summary: shadow, base, soft light, soft shade, fold lighting, warp streaks, weave, thread gaps, edge lines, stitches, widget alpha. Parameters: w default 0.7 (0.4 to 1.4), z default 1 (0.5 to 2.4), t default 0.9 (dark mode x1.25). Per-instance offset = stable hash of instanceId (0 to 420 dp), shared by layers 4 to 7. Clip to the shape path.

## 5. Stitches
Running, Topstitch, Blanket, None. Dimensions, rows, hand variation, ply twist (62 degrees), highlight direction (-0.45, -0.89), glyph cache (0.5 dp quantisation), exclusions (ghost icons, background opacity 0.3 or less, style None) are as in 01 §6. Path walking uses `rrAt` and the `rnd(i)` hash from the original 02 §4.5 **[Source needed: exact functions; they are required for pixel parity with the prototype]**.

## 6. Colour resolution and contrast guard
Order: preset colours for appearance, then shade (+/-30% toward white or black), then user overrides, then secondary text = ink blended 30% toward base, then guard.

Guard minimums: primary text 5.0, secondary text 4.7, accent graphics 3.2 (audit thresholds are 4.5 / 4.5 / 3.0; headroom is intentional for texture). Algorithm:
1. Compute the average colour of the baked area behind the text region (base after layers 2 to 8 at representative sample points).
2. Compute WCAG contrast of text colour vs that average.
3. If below minimum, move the text colour's lightness only (HSL/OKLCH L) toward black or white, whichever reaches the minimum with the smaller change; hue and chroma stay.
4. If a user-chosen colour fails, keep it and show a non-blocking hint.

Audit result to keep: 18 of 30 secondary-text cases fail the 4.5 threshold without the guard (the old 13 was stale).

Build gates: a unit test across every preset x appearance fails if the guard cannot reach the minimums; a golden test measures contrast on baked pixels.

## 7. Textures
Sourcing order: own photography, then CC0 libraries, then procedural denim (see 01 §7). Pipeline: crop centre, measure thread spacing, resample to about 14 px at 1024, seamless blend 28 px, subtract 26 px blur, normalise amplitude to 0.15 (0.17 Ivory and Pearl). Ship 1024x1024 grayscale lossless WebP.

Procedural denim: 75-ridge twill with yarn irregularity; raw adds 8% pale speckles; wash adds mottling amplitude 0.12.

Texture intensity default 0.9 (the prototype UI used 0.8; engine 0.9 is chosen).

## 8. Typography
Five families: DM Sans, Fraunces, Jost, Nunito, DM Mono. Slab dropped from v1. Confirm each font licence in the ledger.

## 9. Caching and performance
Bitmap LRU cache keyed by (resolved spec hash, widthPx, heightPx, density, zoom, seed). Bake on `Dispatchers.Default`. Budget: 100 ms or less for a 4x2 running-stitch widget (validate in S2/S6). Fallback while baking: solid base plus one-line hem; never blank.

## 10. Licence ledger
One row per asset: file, source, author, licence, proof URL or receipt. Blocks release until complete (R5). Prototype textures and wallpapers are not releasable.

## 11. Acceptance
Native render matches prototype exports for 3 presets x 3 stitch styles (spike S6); contrast gates pass; no blank widgets in any failure path.
