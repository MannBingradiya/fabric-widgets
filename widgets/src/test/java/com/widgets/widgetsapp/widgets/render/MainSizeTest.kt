package com.widgets.widgetsapp.widgets.render

import android.appwidget.AppWidgetManager
import android.os.Bundle
import android.util.SizeF
import com.widgets.widgetsapp.widgets.render.MainSize.Box
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MainSizeTest {
    /** 11 sizes in one list (the cell sizes the realme launcher steps through, #96, #102). */
    private val realme = listOf(
        Box(230f, 174f), Box(148f, 264f), Box(230f, 264f), Box(148f, 354f), Box(148f, 444f),
        Box(148f, 534f), Box(230f, 354f), Box(230f, 444f), Box(312f, 174f), Box(230f, 534f),
        Box(312f, 264f)
    )

    @Test
    fun noListUsesThePortraitSize() {
        assertEquals(Box(146f, 180f), MainSize.pick(146, 180, emptyList()))
    }

    @Test
    fun noListAndNoMinMaxBakesWhateverGlanceDraws() {
        assertNull(MainSize.pick(0, 0, emptyList()))
        assertNull(MainSize.pick(146, 0, emptyList()))
        assertTrue(MainSize.isMain(Box(110f, 110f), null))
    }

    @Test
    fun oneListedSizeIsTheMainSize() {
        assertEquals(Box(146.3f, 146.3f), MainSize.pick(146, 146, listOf(Box(146.3f, 146.3f))))
    }

    @Test
    fun portraitAndLandscapePicksPortrait() {
        val sizes = listOf(Box(300f, 120f), Box(180f, 200f))
        assertEquals(Box(180f, 200f), MainSize.pick(180, 200, sizes))
    }

    @Test
    fun manySizesPicksTheOneClosestToPortrait() {
        assertEquals(Box(148f, 534f), MainSize.pick(148, 534, realme))
        assertEquals(Box(230f, 264f), MainSize.pick(229, 266, realme))
    }

    @Test
    fun listWithoutMinMaxTakesTheFirstSize() {
        assertEquals(realme.first(), MainSize.pick(0, 0, realme))
    }

    @Test
    fun onlyOneOfManySizesIsBaked() {
        val main = MainSize.pick(148, 534, realme)
        assertEquals(1, realme.count { MainSize.isMain(it, main) })
    }

    @Test
    fun matchToleratesFractionalDp() {
        val main = Box(146f, 146f)
        assertTrue(MainSize.isMain(Box(146.4f, 145.6f), main))
        assertFalse(MainSize.isMain(Box(146.6f, 146f), main))
        assertFalse(MainSize.isMain(Box(146f, 147f), main))
    }

    @Test
    fun sameDpRuleOnSmallAndLargeScreens() {
        // A 2x2 cell is a similar dp size on a 320 dpi and a 560 dpi phone; px never enters the rule.
        val small = listOf(Box(146.3f, 146.3f), Box(300.5f, 146.3f))
        val large = listOf(Box(157.7f, 162.9f), Box(330.2f, 162.9f))
        assertEquals(Box(146.3f, 146.3f), MainSize.pick(146, 146, small))
        assertEquals(Box(157.7f, 162.9f), MainSize.pick(157, 163, large))
    }

    @Test
    fun readsTheOptionsBundle() {
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 148)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 534)
            putParcelableArrayList(
                AppWidgetManager.OPTION_APPWIDGET_SIZES,
                ArrayList(realme.map { SizeF(it.widthDp, it.heightDp) })
            )
        }
        assertEquals(Box(148f, 534f), MainSize.fromOptions(options))
    }

    @Test
    fun emptyBundleBakesEverything() {
        assertNull(MainSize.fromOptions(Bundle()))
    }
}
