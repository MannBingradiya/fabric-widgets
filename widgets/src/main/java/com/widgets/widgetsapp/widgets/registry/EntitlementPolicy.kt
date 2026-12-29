package com.widgets.widgetsapp.widgets.registry

import com.widgets.widgetsapp.core.data.billing.ProState
import com.widgets.widgetsapp.core.fabric.color.FabricPresets

/**
 * Every Pro gate (01 §12 "all gating goes through EntitlementPolicy"; #160). Pro, user decision:
 * the presets that are not free (03 §6: free are Ivory, Oatmeal, Charcoal Linen, Indigo and
 * Midnight Denim, all stitch styles), saving your own presets, and Pro-tier definitions (none yet).
 * Every fabric control stays free. A pending purchase is not Pro.
 *
 * Only new placements and saves are gated: widgets already placed keep their look after a
 * downgrade (user decision).
 */
object EntitlementPolicy {
    fun isPro(state: ProState): Boolean = state == ProState.PRO

    /** A preset key the catalogue does not know draws the default cloth, so it counts as free. */
    fun isProPreset(presetKey: String): Boolean = FabricPresets.byKey(presetKey)?.free == false

    fun canPlace(state: ProState, presetKey: String, tier: DefinitionTier): Boolean =
        isPro(state) || (!isProPreset(presetKey) && tier == DefinitionTier.FREE)

    fun canSavePreset(state: ProState): Boolean = isPro(state)
}
