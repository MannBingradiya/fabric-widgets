package com.widgets.widgetsapp.widgets.clock

import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import org.junit.Assert.assertEquals
import org.junit.Test

class ClockGeometryTest {
    private fun spec(widthDp: Int, heightDp: Int, density: Float = 2f) = FabricChoice().toSpec(
        widthPx = (widthDp * density).toInt(),
        heightPx = (heightDp * density).toInt(),
        density = density,
        instanceId = "7",
        night = false
    )

    @Test
    fun squareWidgetLosesShadowMarginAndInset() {
        // 146 dp: shadow margin 12 each side gives a 122 dp patch; 12 dp inset each side: 98.
        assertEquals(98f, ClockGeometry.sideDp(spec(146, 146)), 0.01f)
        assertEquals(196, ClockGeometry.sidePx(spec(146, 146)))
    }

    @Test
    fun wideWidgetUsesTheShortSide() {
        assertEquals(98f, ClockGeometry.sideDp(spec(300, 146)), 0.01f)
    }

    @Test
    fun tinyWidgetNeverGivesZero() {
        assertEquals(1f, ClockGeometry.sideDp(spec(10, 10)), 0.01f)
        assertEquals(2, ClockGeometry.sidePx(spec(10, 10)))
    }
}
