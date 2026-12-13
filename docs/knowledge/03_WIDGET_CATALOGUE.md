# 03 — Widget Catalogue and Definitions (v2, rebuilt from 01 v1.2)

The original 03 (with the 189-definition list and the §3 accent table) was not available. This file defines the registry format and the release grouping from facts in 01. Anything that needs the original data is marked **[Source needed]**.

## 1. Counts
257 prototype entries collapse to 189 native definitions. The 69 app-shortcut entries become one `app_shortcut`. Release grouping:

| Group | Definitions |
|---|---|
| v0.9 | 12 |
| v1.0 (adds) | 10 (total 22 core) |
| v1.0.1 (stretch) | 12 (total 34) **[Source needed: the 12 names]** |
| Later waves | 155 **[Source needed: wave split. Earlier figures 87 + 62 = 149 do not add up to 155; reconcile with the original 03 §6.2]** |

## 2. Core definitions
v0.9: `clock-an0`, `clock-an1`, `clock-dg0`, `clock-dg1`, `clock-ov0`, `cal-cal1`, `cal-cal5`, `bat-bat0`, `bat-bat1`, `wx-wx0`, `wx-wx2`, `app_shortcut`.
Added in v1.0: `clock-an4`, `clock-dg2`, `clock-dg5`, `clock-dg6`, `clock-dy0`, `cal-cal7`, `bat-bat4`, `bat-bat6`, `wx-wx3`, `wx-wx4`.

## 3. Definition record (bundled JSON, immutable)

```json
{
  "id": "clock-an0",
  "name": "TBD",
  "category": "clock",
  "family": "analog_clock",
  "providerKey": "ClockAnalogProvider",
  "supportedSizes": ["2x2"],
  "materials": ["linen", "denim"],
  "appearances": ["light", "dark"],
  "configSchemaVersion": 1,
  "dataSource": "system_time",
  "capabilities": [],
  "updatePolicy": "system_driven",
  "tier": "FREE_OR_PRO",
  "wave": "v0.9",
  "defaultAccent": "per-category table"
}
```

Field rules: `id` is stable forever; `capabilities` lists permissions needed (empty for clocks, battery, calendar basic; none for city-based weather; `ACCESS_COARSE_LOCATION` only when "use my location" is enabled); `updatePolicy` is one of `system_driven`, `midnight_worker`, `power_events`, `weather_worker`, `user_action`. Names and supported sizes per definition **[Source needed]**.

## 4. Registry
`WidgetDefinitionRegistry` loads the JSON at startup and exposes `get(id)`, `all()`, `byCategory(c)`, `byWave(w)`. Adding a widget = definition JSON + family config model and validator + renderer + data source (if needed) + tests + catalogue assets. No unrelated family code changes.

## 5. Per-category accents
Adopted (decision D12). **[Source needed: the table values from the original 03 §3.]** Accents are registry defaults; users may override; the contrast guard (02 §6) still applies.

## 6. Free and Pro
Free: Ivory, Oatmeal, Charcoal Linen; Indigo, Midnight Denim, all in v0.9 and v1.0. Pro (one-time): remaining presets, user presets, other Pro-gated options as listed in 01 §12.2 **[Source needed: exact Pro gate list]**. All gating goes through `EntitlementPolicy`.

## 7. Honest capability tiers
App shortcut uses the installed app's icon. Toggles open settings panels. Compass is a launch tile. Clipboard history is Saved clips. Music, earbuds, steps, contacts, sensor widgets are later waves and each needs its own permission spec first.

## 8. Acceptance per widget
Discoverable in catalogue; preview matches launcher; config valid and persisted; correct launcher rendering at each supported size; data freshness per update policy; permission-denied and offline states; resize; removal cleanup; accessibility (contrast, labels, touch targets).
