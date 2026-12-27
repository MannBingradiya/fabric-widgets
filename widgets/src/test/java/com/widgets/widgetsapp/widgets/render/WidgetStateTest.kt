package com.widgets.widgetsapp.widgets.render

import android.content.res.Configuration
import com.widgets.widgetsapp.core.data.db.InstanceWithConfig
import com.widgets.widgetsapp.core.data.db.WidgetConfigEntity
import com.widgets.widgetsapp.core.data.db.WidgetInstanceEntity
import com.widgets.widgetsapp.core.data.db.WidgetStatus
import com.widgets.widgetsapp.core.fabric.engine.PatchShape
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetStateTest {
    private fun row(
        status: String = WidgetStatus.ACTIVE,
        fabric: String? = """{"preset":"indigo"}""",
        definition: String = "clock-an0"
    ) = InstanceWithConfig(
        WidgetInstanceEntity(42, 7, definition, "ClockAnalogProvider", "2x2", status, 0, 0),
        fabric?.let { WidgetConfigEntity(42, 1, it, "{}", 0) }
    )

    @Test
    fun claimedRowGivesItsFabricAndTheDatabaseIdAsKey() {
        val state = WidgetState.of(7, row())
        assertTrue(state.claimed)
        assertEquals("indigo", state.choice.preset)
        assertEquals("42", state.instanceKey)
        assertEquals("clock-an0", state.definitionId)
    }

    @Test
    fun specCarriesTheProviderShape() {
        val state = WidgetState.of(7, row())
        assertEquals(PatchShape.ROUNDED_RECT, state.spec(100f, 50f, 2f, false).shape)
        assertEquals(PatchShape.PILL, state.spec(100f, 50f, 2f, false, PatchShape.PILL).shape)
    }

    @Test
    fun definitionComesFromTheRowOrTheProviderDefault() {
        assertEquals("clock-an1", WidgetState.of(7, row(definition = "clock-an1")).definitionId)
        assertEquals("clock-an0", WidgetState.of(7, null).definitionId)
        assertEquals("clock-dg0", WidgetState.of(7, null, "clock-dg0").definitionId)
    }

    @Test
    fun noRowOrOrphanedRowIsUnclaimed() {
        listOf(WidgetState.of(7, null), WidgetState.of(7, row(WidgetStatus.ORPHANED))).forEach {
            assertFalse(it.claimed)
            assertEquals(FabricChoice(), it.choice)
            assertEquals("unclaimed-7", it.instanceKey)
        }
        val noConfig = WidgetState.of(7, row(fabric = null))
        assertTrue(noConfig.claimed)
        assertEquals(FabricChoice(), noConfig.choice)
    }

    @Test
    fun specUsesPixelSizeAndNeverZero() {
        val state = WidgetState.of(7, row())
        val spec = state.spec(110f, 110.4f, 2.75f, night = false)
        assertEquals(303, spec.widthPx)
        assertEquals(304, spec.heightPx)
        assertEquals(2.75f, spec.density)
        assertEquals(1, state.spec(0f, 0f, 2f, false).widthPx)
    }

    @Test
    fun nightFollowsTheUiMode() {
        val night = Configuration().apply { uiMode = Configuration.UI_MODE_NIGHT_YES }
        val day = Configuration().apply { uiMode = Configuration.UI_MODE_NIGHT_NO }
        assertTrue(WidgetState.isNight(night))
        assertFalse(WidgetState.isNight(day))
    }
}
