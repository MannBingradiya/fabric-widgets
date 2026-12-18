# Spike log — v0.1 F4

PLAN_01 F4: each spike gets a written result (pass, fail, fallback chosen). Spike code lives in the debug-only `:spike` module and is deleted after v0.5 rebuilds the real code; only this log is kept.

Test devices: one Samsung phone (One UI launcher) and one aggressive-battery OEM phone. No emulator, no Pixel, no Android 16 (API 36) device yet.

| ID | Question | Device(s) + Android version | Method | Result | Status | Fallback chosen | Follow-up for v0.5 |
|---|---|---|---|---|---|---|---|
| S1 | `AnalogClock` hands styled to the fabric (readable on a baked dial, Light and Dark) | | | | Not started | | |
| S2 | Baked bitmap as widget background: 6 widgets, no transaction-size error or visible lag | | | | Not started | | |
| S3 | Bundled font in `TextClock` | | | | Not started | | |
| S4 | Pin flow plus pending binding on 3 launchers | | | | Not started | | Only 2 of 3 launchers available (Samsung, OEM); third launcher is a known gap |
| S5 | Billing sandbox: purchase, acknowledge, restore, reinstall | none | not run | No Play Console account approved yet | **Carried to v0.5** (allowed by PLAN_01) | Client-only check first | Run once the Play account is approved and a test product exists |
| S6 | Native render matches prototype exports (3 presets × 3 stitch styles) | | | | Not started | | |
| S7 | WorkManager staleness on an aggressive-battery OEM | | | | Not started | | |
| S8 | API 36 edge-to-edge and predictive back (sample screen, ConfigureActivity) | | | | Not started | | No API 36 device: code-level checks first, device test on Android 16 later |

Reference for S6: `docs/knowledge/Prototype/Fabric Studio – Linen & Denim Widgets.html`. Not used: `docs/knowledge/Photos/` (provenance unknown, licence blocker R5).
