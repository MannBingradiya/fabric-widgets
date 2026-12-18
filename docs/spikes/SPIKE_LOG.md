# Spike log — v0.1 F4

PLAN_01 F4: each spike gets a written result (pass, fail, fallback chosen). Spike code lives in the debug-only `:spike` module and is deleted after v0.5 rebuilds the real code; only this log is kept.

Test devices: one Samsung phone (One UI launcher) and one aggressive-battery OEM phone. No emulator, no Pixel, no Android 16 (API 36) device yet.

| ID | Question | Device(s) + Android version | Method | Result | Status | Fallback chosen | Follow-up for v0.5 |
|---|---|---|---|---|---|---|---|
| S1 | `AnalogClock` hands styled to the fabric (readable on a baked dial, Light and Dark) | | | | Not started | | |
| S2 | Baked bitmap as widget background: 6 widgets, no transaction-size error or visible lag | Xiaomi M2101K7BI (MIUI), Android 13 (API 33), density 2.75 | Glance widget `S2BakeWidget` (`SizeMode.Exact`, bitmap baked at the exact size by `ClothBaker`). `S2HostActivity` hosts 6 instances through its own `AppWidgetHost` (after `adb shell appwidget grantbind`) and runs `updateAll` 5 times; times and errors from logcat | 6 of 6 bound and drawn (cloth + stitches). Each bitmap 814×374 px (296×136 dp), 1189 KB; about 7 MB for 6. No `TransactionTooLarge`, no failed binder transaction, no crash. Bake per widget 105–282 ms (Charcoal 152–282, Indigo 105–119). `updateAll` for 6: 537 ms on the first round (6 bakes), 70–106 ms after (bitmap kept for the Glance session, not re-baked) | **Pass on size and errors; fail on the 100 ms bake budget** | Cache baked bitmaps per preset, stitch and size; bake off the main thread (already done) | Placement and scroll lag in the MIUI launcher itself not tested (widgets not placed on the home screen in this session): test by hand. MIUI blocks broadcast start without Autostart (`process is not permitted to auto start`): check in S7. Bake time on the Samsung not measured |
| S3 | Bundled font in `TextClock` | | | | Not started | | |
| S4 | Pin flow plus pending binding on 3 launchers | | | | Not started | | Only 2 of 3 launchers available (Samsung, OEM); third launcher is a known gap |
| S5 | Billing sandbox: purchase, acknowledge, restore, reinstall | none | not run | No Play Console account approved yet | **Carried to v0.5** (allowed by PLAN_01) | Client-only check first | Run once the Play account is approved and a test product exists |
| S6 | Native render matches prototype exports (3 presets × 3 stitch styles) | Xiaomi M2101K7BI (MIUI), Android 13 (API 33); prototype in headless Chrome | `ClothBaker` ports the prototype `.w` stack to `Canvas` (base, `sk`/`lm` soft light, two radial gradients, weave overlay + multiply with contrast 1.1 / brightness 1.8, stitches). Tiles extracted from the prototype HTML at build time. `S6BakeActivity` bakes Ivory, Charcoal, Indigo × run, top, blanket, Light, at 312×152 CSS px × 2. `spike/tools/s6_compare.py` screenshots the prototype cells and compares | Mean absolute difference 2.4 of 255 over the 9 cells (worst 3.0, Charcoal top). Differences only on stitches (thread fuzz strokes and hole rim not ported) and the outer shadow. Bake 624×304 px: 62–205 ms (first bake includes tile load) | **Pass** | none needed | Port fuzz strokes if a closer stitch match is wanted. Run `s6_compare.py` again when E1 replaces the spike baker |
| S7 | WorkManager staleness on an aggressive-battery OEM | | | | Not started | | |
| S8 | API 36 edge-to-edge and predictive back (sample screen, ConfigureActivity) | | | | Not started | | No API 36 device: code-level checks first, device test on Android 16 later |

Reproduce S6: build the debug APK, open "Spike S6 bake", `adb pull /sdcard/Android/data/com.widgets.widgetsapp/files/s6 <dir>`, then `python spike/tools/s6_compare.py export --chrome <chrome.exe> --out <out>` and `python spike/tools/s6_compare.py compare --native <dir> --prototype <out>/prototype.png --out <out>`. The comparison sheet is not committed: it contains the prototype tiles.

Reproduce S2: `adb shell appwidget grantbind --package com.widgets.widgetsapp`, then `adb shell am start -n com.widgets.widgetsapp/com.widgets.widgetsapp.spike.S2HostActivity --ei rounds 5`, and read `S2 ` lines in logcat.

Reference for S6: `docs/knowledge/Prototype/Fabric Studio – Linen & Denim Widgets.html`. Not used: `docs/knowledge/Photos/` (provenance unknown, licence blocker R5).
