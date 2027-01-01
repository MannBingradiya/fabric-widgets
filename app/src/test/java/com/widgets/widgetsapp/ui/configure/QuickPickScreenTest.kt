package com.widgets.widgetsapp.ui.configure

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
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
 * T1b (#162): the quick-pick rows of widget set-up have a name TalkBack reads and a touch area of
 * at least 48 dp, with the system font at 200%.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class QuickPickScreenTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun rowsAreLabelledLargeEnoughAndPick() {
        val picked = mutableListOf<QuickPickOption>()
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, LARGE_FONT)) {
                QuickPickScreen(QuickPick.OPTIONS) { picked += it }
            }
        }
        val rows = rule.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        assertEquals(QuickPick.OPTIONS.size, rows.size)
        rows.forEach { row ->
            val label = row.config.getOrNull(SemanticsProperties.Text)?.joinToString().orEmpty()
            assertTrue("no label", label.isNotBlank())
            assertTrue("$label too small", row.size.height / rule.density.density >= MIN_TOUCH_DP)
        }
        rule.onNodeWithText("Ivory").performClick()
        assertEquals("ivory", picked.single().choice.preset)
    }

    private companion object {
        const val LARGE_FONT = 2f
        const val MIN_TOUCH_DP = 48f
    }
}
