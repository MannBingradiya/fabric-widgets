package com.widgets.widgetsapp.spike

import org.junit.Assert.assertEquals
import org.junit.Test

class S1ClockWidgetTest {
    @Test
    fun wideWidgetIsLimitedByHeight() {
        // 312x152: half width 144, height 128 -> 128.
        assertEquals(128f, S1ClockWidget.analogSideDp(312f, 152f), 1e-4f)
    }

    @Test
    fun narrowWidgetIsLimitedByHalfWidth() {
        // 200x200: half width 88, height 176 -> 88.
        assertEquals(88f, S1ClockWidget.analogSideDp(200f, 200f), 1e-4f)
    }

    @Test
    fun tinyWidgetNeverGoesBelowOne() {
        assertEquals(1f, S1ClockWidget.analogSideDp(10f, 10f), 1e-4f)
    }
}
