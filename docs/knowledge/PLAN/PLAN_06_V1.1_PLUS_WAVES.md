# v1.1 Onward — Capability Waves (155 remaining definitions)

Effort: re-estimate after v1.0 from measured velocity. The wave split in the original 03 §6.2 was not available; earlier figures (87 + 62) do not add up to 155, so this file groups work by capability, not by definition counts. Group sizes are filled in once 03 is reconciled.

## Rule for every wave
Before a wave starts: a feature spec per capability (definitions, sizes, config schema, data source, permission/capability, update policy, error and empty states, tests). Release only when the wave's capability passes its permission, offline and device-variation tests. If a capability depends on device-specific behaviour, show "unavailable" instead of inventing data.

## Proposed order (proposal, confirm priorities)
Ordered from least risk to most, so each wave reuses what the previous proved.

| Wave | Capability | New permission or integration | Main risk | Key tests |
|---|---|---|---|---|
| v1.1 | More local widgets using existing families (clock, calendar, battery, weather, quotes/facts, productivity: notes, tasks, counters, countdowns, Saved clips) | None new; Room tables from v1.0.1 | Config schema growth | Config migration, schema validators, offline |
| v1.2 | Photos and folders | Photo Picker, persisted URI; PackageManager queries | Deleted URIs, launcher variation | URI revoked, missing file, large images |
| v1.3 | Calendar agenda | `READ_CALENDAR` (only now) | Privacy, recurring events, time zones | Permission denied/revoked, recurrence |
| v1.4 | Contacts and messaging shortcuts | Contact picker or `READ_CONTACTS`; installed-app intents | Privacy | Denied, app not installed |
| v1.5 | Device info and system shortcuts | Public APIs, settings panels | Restricted settings | Panel opens, unsupported device |
| v1.6 | Music | MediaSession and/or notification-listener access | Player variation, policy scrutiny | No session, multiple players, access revoked |
| v1.7 | Earbuds and watch battery | Bluetooth connect permission | Devices that do not expose battery | Device not exposing data, permission revoked |
| v1.8 | Health and sensors (steps, compass) | Activity recognition, sensors | Policy, battery cost, sensor absence | Sensor missing, battery impact |
| later | Games and remaining decorative families | none or local | Low | Standard matrix |

Wallpaper remote catalogue, accounts, cloud sync and widget sharing are not planned; they would each need a new decision and design.

## Per-wave template (copy for each wave)
1. Goal and definition list.
2. Feature specs approved.
3. Tasks, owners, effort (after estimate).
4. Test plan: widget matrix, permission flows, offline, device variation, accessibility, performance, regression of previous versions.
5. Play compliance delta: new permissions, Data safety updates, privacy policy updates, any foreground-service or special-access declarations.
6. Exit criteria and upgrade test from previous version.

## Release rhythm
Ship a wave only when its exit criteria pass; do not bundle two risky capabilities (for example music and Bluetooth) in one release.
