---
name: feature-core-fabric
description: How colour resolution and the contrast guard in :core-fabric work (15 Linen/Denim presets, shade with per-preset clamp, user overrides and hints, secondary text, OKLCH lightness-only guard, 5.0/4.7/3.2 build gate). Use when changing preset colours, the resolver or the guard, when adding a preset, or when ContrastGateTest fails.
---

# core-fabric (colour and contrast)

Source of truth: `docs/features/core-fabric.md`. Read it before changing anything here.

## Key files
- `core-fabric/src/main/java/com/widgets/widgetsapp/core/fabric/color/` — `ColorMath.kt`, `FabricPresets.kt`, `ContrastGuard.kt`, `ColorResolver.kt`
- Tests: `core-fabric/src/test/java/.../color/` — `ContrastGateTest` is the build gate

## Workflows
- Final colours: `ColorResolver.resolve(ColorRequest(preset, appearance, shade, overrides, categoryAccent))`.
- Show a hint when `ResolvedColors.hints` is not empty (a user colour misses its minimum).
- Shade slider limit: use `ResolvedColors.shade`, the value after the per-preset clamp.

## Rules
- A preset change or a new preset must keep `ContrastGateTest` green at shade 0 and ±30. Never lower a minimum to pass it.
- The guard moves lightness only (02 §6). Do not change hue or chroma, and never change a user-chosen colour.
- Palette values come from the prototype; record any change and the reason in the feature doc.
- `ColorMath` is a hot path: no logging there.
