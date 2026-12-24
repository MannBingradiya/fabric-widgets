package com.widgets.widgetsapp.feature.detail

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.core.fabric.color.Material
import com.widgets.widgetsapp.feature.theme.SettingsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DetailScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val backend = FakeDetailBackend()
    private val viewModel = DetailViewModel(backend) { java.time.LocalTime.NOON }

    private fun show() = rule.setContent {
        SettingsTheme(AppSettings()) { DetailRoute(viewModel = viewModel) }
    }

    @Test
    fun steppersChangeValuesAndStopAtTheEnd() {
        show()
        rule.onNodeWithContentDescription("Increase Fabric zoom").performScrollTo().performClick()
        rule.onNodeWithText("1.15×").assertExists()
        rule.onNodeWithText("Reset fabric").performScrollTo().performClick()
        rule.onNodeWithText("1.00×").assertExists()
        repeat(6) {
            rule.onNodeWithContentDescription(
                "Decrease Fabric shade"
            ).performScrollTo().performClick()
        }
        rule.onNodeWithText("-30").assertExists()
        rule.onNodeWithContentDescription("Decrease Fabric shade").assertIsNotEnabled()
        rule.waitForIdle()
        assertTrue(backend.previews.any { it.shade == -30 })
    }

    @Test
    fun picksSaveAndAdd() {
        show()
        rule.onNodeWithText("Denim").performClick()
        assertEquals(Material.DENIM, viewModel.state.value.material)
        rule.onNodeWithText("Blanket").performScrollTo().performClick()
        rule.onNodeWithText("Save preset · Pro").performScrollTo().performClick()
        rule.onNodeWithText(
            "Saving presets is part of Pro, which comes in a later version."
        ).assertExists()
        rule.onNodeWithText("Add to home screen").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals("BLANKET", backend.pins.single().stitch)
        rule.onNodeWithText("Confirm on the home screen to add the widget.").assertExists()
    }
}
