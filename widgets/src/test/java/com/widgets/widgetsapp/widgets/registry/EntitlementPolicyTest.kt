package com.widgets.widgetsapp.widgets.registry

import com.widgets.widgetsapp.core.data.billing.ProState
import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Pro gates (#160): only Pro presets, Pro-tier definitions and saving presets are Pro. */
class EntitlementPolicyTest {
    @Test
    fun theFiveFreePresetsAreTheOnesThe03SpecNames() {
        val free = FabricPresets.ALL.filterNot { EntitlementPolicy.isProPreset(it.key) }
        assertEquals(listOf("ivory", "oat", "char", "indigo", "midnight"), free.map { it.key })
        assertFalse(EntitlementPolicy.isProPreset("no-such-preset"))
    }

    @Test
    fun freeUsersPlaceFreePresetsOnFreeDefinitionsOnly() {
        val free = ProState.FREE
        assertTrue(EntitlementPolicy.canPlace(free, "ivory", DefinitionTier.FREE))
        assertFalse(EntitlementPolicy.canPlace(free, "pearl", DefinitionTier.FREE))
        assertFalse(EntitlementPolicy.canPlace(free, "ivory", DefinitionTier.PRO))
        assertFalse(EntitlementPolicy.canSavePreset(free))
    }

    @Test
    fun aPendingPurchaseIsNotPro() {
        assertFalse(EntitlementPolicy.isPro(ProState.PENDING))
        assertFalse(EntitlementPolicy.canPlace(ProState.PENDING, "pearl", DefinitionTier.FREE))
        assertFalse(EntitlementPolicy.canSavePreset(ProState.PENDING))
    }

    @Test
    fun proPlacesAndSavesEverything() {
        assertTrue(EntitlementPolicy.canPlace(ProState.PRO, "pearl", DefinitionTier.PRO))
        assertTrue(EntitlementPolicy.canSavePreset(ProState.PRO))
    }
}
