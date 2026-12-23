package com.widgets.widgetsapp.core.fabric.engine

import com.widgets.widgetsapp.core.fabric.color.Appearance
import com.widgets.widgetsapp.core.fabric.color.ColorRequest
import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TimedBakeTest {
    @Test
    fun timerSplitsPhasesFromAClock() {
        var now = 0L
        val timer = PhaseTimer { now }
        now = 2_000_000
        timer.mark("a")
        now = 5_500_000
        timer.mark("b")
        assertEquals(listOf(TimedBake.Phase("a", 2.0), TimedBake.Phase("b", 3.5)), timer.phases)
    }

    @Test
    fun bakeTimedListsEveryPhaseInLayerOrder() {
        val spec = FabricSpec(
            ColorRequest(FabricPresets.byKey("ivory")!!, Appearance.LIGHT),
            200,
            120,
            2f,
            "t"
        )
        val timed = FabricEngine().bakeTimed(spec)
        assertEquals(
            listOf(
                "bitmap", "shadow", "base", "light", "fold",
                "warp", "weave", "edges", "stitches"
            ),
            timed.phases.map { it.name }
        )
        assertEquals(200, timed.bitmap.width)
        assertEquals(0, timed.textureLayers)
        assertTrue(timed.totalMs >= 0.0)
        assertTrue(timed.phaseText().startsWith("bitmap "))
    }
}
