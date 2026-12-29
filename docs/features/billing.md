# billing: Pro unlock

## Purpose
Free plus a one-time Pro unlock (01 §12, 03 §6). Built in v0.9 M1a (#160) without a store: the user has no Play Console account yet, so debug builds use a fake store with test buttons, and release builds say "Pro is not available yet" and never unlock. M1b puts Google Play Billing behind the same `ProPurchases` interface (needs the Play account and approval of the Play Billing library); purchase verification on the backend is M2.

What Pro unlocks (user decision, #160):
- Placing a Pro preset: every preset except Ivory, Oatmeal and Charcoal (Linen), and Indigo and Midnight (Denim).
- Saving your own presets.
- Pro-tier widget definitions (none exist yet; all 12 are Free).

Free: every fabric control (material, appearance, stitch, shade, texture, weave, zoom), the five free presets and all 12 widgets. A Pro preset can be tried in the Detail preview.

## Module and key files
- `core-data/.../billing/Entitlement.kt`: `ProState` (FREE, PENDING, PRO), `PurchaseResult`, the `ProPurchases` and `ProTesting` interfaces, `UnavailableProPurchases`, `EntitlementStore` (DataStore file `entitlement`), `ProUnlock`.
- `core-data/.../billing/BillingModule.kt`: Hilt bindings for the store and `ProUnlock`.
- `core-data/src/debug/.../billing/StoreModule.kt`: binds `FakeProPurchases` (debug builds only).
- `core-data/src/release/.../billing/StoreModule.kt`: binds `UnavailableProPurchases`.
- `widgets/.../registry/EntitlementPolicy.kt`: every Pro gate.
- `feature/.../paywall/PaywallScreen.kt`, `PaywallViewModel.kt`: the Paywall.
- `feature/.../detail/DetailViewModel.kt`, `DetailScreen.kt`, `SavePreset.kt`: the Detail gates and the "Name this preset" dialog.
- `app/src/main/res/xml/data_extraction_rules.xml`, `backup_rules.xml`: leave the entitlement out of backups.

## Public entry points
- `ProUnlock` (inject with Hilt): `state` (Flow of `ProState`), `available`, `testing`, `buy()`, `restore()`, `revoke()`.
- `EntitlementPolicy`: `isPro(state)`, `isProPreset(key)`, `canPlace(state, presetKey, tier)`, `canSavePreset(state)`. All gating goes through it (01 §12).
- `PaywallRoute(onBack)`, `PaywallScreen(pro, status, available, actions)`; route `Routes.PAYWALL` ("paywall").
- `DetailRoute(onBack, modifier, onPaywall)`, `SettingsRoute(onLicences, modifier, onPro)`.

## Workflows
1. **Buy:** Paywall → "Unlock Pro" → `ProUnlock.buy()`. Unlocked gives PRO; pending gives PENDING ("Payment pending. Pro unlocks when it clears"); failed, cancelled or unavailable change nothing and say so. A second tap while the store is busy is ignored.
2. **Restore:** "Restore purchase" → `ProUnlock.restore()`. Found gives PRO; nothing found gives FREE ("No Pro purchase found on this account").
3. **Refund or void (01 §12 step 5):** `revoke()` sets FREE. Placed widgets keep their look (user decision); only new placements, edits that place, and saving presets lock again. Settings and saved presets are kept.
4. **Detail gates ("try, then paywall", user decision):** every preset chip stays selectable and the preview shows it. "Add to home screen" with a Pro preset (or a Pro-tier definition) opens the Paywall for a Free or pending user instead of pinning. "Save preset · Pro" opens the Paywall; for Pro it reads "Save preset" and asks for a name (empty takes "My <preset>", at most 40 characters), then saves to `user_preset` through `LibraryRepository.savePreset`.
5. **Settings:** the "Pro" section opens the Paywall, which shows "Pro unlocked. Thank you." when owned.
6. **Debug test store:** the Paywall shows "Test store (debug build only)" with Test: unlock, pending payment, failed payment and refund. The fake keeps ownership in memory only; the app reads the cached `ProState`.
7. **Quick-pick** (`ConfigureActivity`) offers only the five free presets, so it needs no gate.

## Data and permissions
No new permissions and no new libraries. DataStore file `files/datastore/entitlement.preferences_pb`, key `pro_state` (enum name; an unknown value reads as FREE). It is excluded from cloud backup and device transfer (DATABASE_DESIGN §3.6: the store decides Pro on each install, never a restored backup). Logs carry only the state and result names (`entitlement PRO`, `pro purchase: PENDING`); never a token or an order id (`docs/logging.md`). Preset names are user text and are never logged.

## Tests
- `core-data`: `ProUnlockTest` (buy, pending, failed, cancelled, restore found and not found, refund, release never unlocks, unknown stored state), `BillingModuleTest` (debug binds the fake, starts Free), `RoomLibraryRepositoryTest.savePresetStoresTheLookWithTheTime`.
- `widgets`: `EntitlementPolicyTest` (the five free presets, Free, pending and Pro gates).
- `feature`: `PaywallTest` (buy, each state through the test store, cancel and offline, release build, busy tap), `DetailViewModelTest` (Free meets the Paywall, Pro places and saves), `DetailScreenTest` (the Paywall callback, the name dialog, the default name), `AppShellTest` (the Paywall over Detail and Settings keeps the tab).
- `app`: `BackupRulesTest` (both backup files exclude the entitlement file).

## Device check (realme RMX3997, Android 16, debug build, #160)
Log-verified unless marked:
- While Free, "Save preset · Pro" opened the Paywall (`detail save preset: Pro needed`), and "Add to home screen" with Rose on `clock-an1` opened the Paywall without a pin request (`detail add to home clock-an1 rose: Pro needed`).
- Unlock Pro and every test outcome changed the cached state as designed: unlocked gave PRO, failed changed nothing, pending gave PENDING, refund gave FREE (`pro revoked`); restore while owned gave UNLOCKED. The stored file read `pro_state = FREE` after a refund.
- While Pro, Pro presets placed and were claimed (Rose on `clock-an0` id 137 and `clock-an1` id 140; Sage on `clock-an1` after the user tapped Unlock Pro), and Save preset opened the name dialog and saved a preset.
- After the refund the placed Rose widget kept its fabric (user-confirmed).

## Known limits
- No real store until M1b; release builds cannot unlock Pro. The price is not shown (it comes from Play).
- The debug fake forgets ownership when the process ends, so "Restore" after a restart finds nothing.
- No server verification until M2, and no check on app start yet (01 §12 step 3).
- Pro-tier definitions are gated by the policy, but none exist yet.
