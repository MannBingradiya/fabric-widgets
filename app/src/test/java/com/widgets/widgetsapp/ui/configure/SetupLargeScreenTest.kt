package com.widgets.widgetsapp.ui.configure

import android.app.Application
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import com.widgets.widgetsapp.feature.common.READABLE_WIDTH
import com.widgets.widgetsapp.widgets.pin.QuickPick
import com.widgets.widgetsapp.widgets.pin.QuickPickOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * T1c (#164): widget set-up stays usable in a split-screen window and keeps a readable, centred
 * column on a tablet.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class SetupLargeScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val picked = mutableListOf<QuickPickOption>()

    private fun show() = rule.setContent { QuickPickScreen(QuickPick.OPTIONS) { picked += it } }

    @Test
    @Config(qualifiers = "w360dp-h400dp")
    fun quickPickWorksInSplitScreen() {
        show()
        rule.onNodeWithText("Ivory").performClick()
        assertEquals("ivory", picked.single().choice.preset)
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land")
    fun quickPickIsCappedAndCentredOnATablet() {
        show()
        val row = rule.onNodeWithText("Ivory").getBoundsInRoot()
        val window = rule.onRoot().getBoundsInRoot()
        assertTrue("row too wide: ${row.width}", row.width <= READABLE_WIDTH)
        val leftGap = row.left
        val rightGap = window.right - row.right
        // The row text starts after the swatch, so compare the column, not the text.
        assertTrue("column not centred", leftGap > 300.dp && rightGap > 200.dp)
        rule.onNodeWithText("Ivory").performClick()
        assertEquals("ivory", picked.single().choice.preset)
    }
}
