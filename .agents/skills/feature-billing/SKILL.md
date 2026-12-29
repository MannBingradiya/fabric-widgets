---
name: feature-billing
description: How the Pro unlock works (ProState in its own DataStore file, ProPurchases with a debug fake store and a release store that never unlocks, ProUnlock, EntitlementPolicy gates, the Paywall, the Detail "try, then paywall" gates and Save preset, the backup exclusion). Use when adding or changing a Pro gate, the Paywall, purchase or restore handling, Play Billing (M1b), or when a billing, paywall, policy or backup-rule test fails.
---

# billing (Pro unlock)

Source of truth: `docs/features/billing.md`. Read it before changing anything here.

## Key files
- `core-data/src/main/java/com/widgets/widgetsapp/core/data/billing/` — `Entitlement.kt`, `BillingModule.kt`
- `core-data/src/debug/.../billing/StoreModule.kt` (fake store) and `core-data/src/release/.../billing/StoreModule.kt` (unavailable)
- `widgets/src/main/java/com/widgets/widgetsapp/widgets/registry/EntitlementPolicy.kt`
- `feature/src/main/java/com/widgets/widgetsapp/feature/paywall/` — `PaywallScreen.kt`, `PaywallViewModel.kt`
- `feature/src/main/java/com/widgets/widgetsapp/feature/detail/` — `DetailViewModel.kt` (gates), `SavePreset.kt`
- `app/src/main/res/xml/data_extraction_rules.xml`, `backup_rules.xml`

## Workflows
- New Pro gate: add a function to `EntitlementPolicy`, call it where the action happens, open the Paywall when it says no, and test Free, pending and Pro.
- Play Billing (M1b): implement `ProPurchases` with the Play library (needs approval) and bind it in `src/release` and `src/debug`; keep `ProUnlock` and the Paywall unchanged. Acknowledge purchases; map pending, cancelled, failed and offline to `PurchaseResult`.
- A new DataStore file that must not be restored: add an `exclude` to both backup files and to `BackupRulesTest`.

## Rules
- A pending purchase is not Pro.
- Never log purchase tokens, order ids or preset names; log state and result names only.
- Release builds must never unlock without a real store (`ProUnlockTest.releaseBuildsNeverUnlock`).
- Placed widgets keep their look after a downgrade; gate only new placements and saves.
- All fabric controls stay free (user decision, #160).
