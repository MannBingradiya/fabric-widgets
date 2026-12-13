# 04 — Screens and User Flows (v2, rebuilt from 01 v1.2)

I did not have the original 04 and inferred its subject (screens and flows) from the project context. If the original covers something else, tell me and I will redo it. The builder is removed (D5). All screens must support edge-to-edge insets and predictive back (API 36).

## 1. Navigation
Bottom navigation: Home, Explore, Favourites, Settings. Detail/Customise opens from Home or Explore. Wallpapers appear with bundled wallpapers in v1.0.1 (no remote wallpaper service in v1). Paywall and Licences open from Settings or from a locked option.

## 2. Screen specs

| Screen | Purpose | Data | States |
|---|---|---|---|
| Home | Selected material/appearance, featured widgets, saved presets | DataStore, registry, `user_preset` | loading, empty (no presets) |
| Explore | Browse by category, filter free/pro | registry | loading, empty search |
| Detail / Customise | Live preview via Fabric Engine; fabric preset, shade, texture, weave, zoom, stitch style and colour, font, per-family options; Save preset (Pro); Add to home screen | registry, DataStore | bake in progress, invalid config, locked option |
| Favourites | Saved widgets, presets | `favorite`, `user_preset` | empty |
| Settings | Material, appearance, units, default city, permission status, cache clear, privacy, Licences, About | DataStore | permission denied |
| Paywall | One-time Pro unlock, restore purchase | Play Billing, entitlement | purchasing, pending, failed, offline |
| ConfigureActivity | Launcher-started; claims pending placement or shows quick-pick | `pending_placement`, `widget_instance` | expired pending, cancel |
| Licences | Third-party notices, texture/font credits | bundled ledger | n/a |

## 3. Flows

**Customise and place:** Explore, select definition, Detail with live preview, adjust, Add to home screen, system pin confirmation, ConfigureActivity creates instance + config in one transaction, widget renders (01 §5).

**Weather location:** default is manual city (no permission). Optional "Use my location" shows a rationale sheet first, then requests coarse location in the foreground; on denial, fall back to manual city. Returning from system settings rechecks status.

**Pro unlock:** Paywall, Play Billing flow, client acknowledges, Pro unlocks locally, background verify with backend, signed entitlement cached. Restore purchase on reinstall.

**Widget removal:** launcher removes widget, `onDeleted`, DB cascade, file and cache cleanup, worker cancelled when no instances of that family remain.

## 4. Accessibility
Text scaling, content descriptions on all controls and baked numerals, touch targets at least 48 dp, contrast via guard, reduced-motion respected for any animation.

## 5. Screen template for implementation
For each screen record: ID and purpose, entry points, components, user actions, data in/out, ViewModel, repositories, permissions, loading/empty/error states, accessibility, acceptance criteria. Detailed per-screen layouts and copy **[Source needed from original 04 / design assets]**.
