package com.widgets.widgetsapp.feature.explore

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.feature.common.CLOCK
import com.widgets.widgetsapp.feature.common.FakeLibraryRepository
import com.widgets.widgetsapp.feature.common.FontScale
import com.widgets.widgetsapp.feature.common.LARGE_FONT
import com.widgets.widgetsapp.feature.common.SPLIT_SCREEN
import com.widgets.widgetsapp.feature.common.WIDE_SHORT
import com.widgets.widgetsapp.feature.common.assertAccessible
import com.widgets.widgetsapp.feature.common.definition
import com.widgets.widgetsapp.feature.common.registryOf
import com.widgets.widgetsapp.feature.detail.FakeDetailBackend
import com.widgets.widgetsapp.feature.settings.FakeSettingsRepository
import com.widgets.widgetsapp.feature.theme.SettingsTheme
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExploreScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val opened = mutableListOf<String>()
    private val library = FakeLibraryRepository()

    private fun show(scale: Float = 1f) {
        val viewModel = ExploreViewModel(
            registryOf(CLOCK, definition("bat-bat0", category = "battery")),
            library,
            FakeSettingsRepository(),
            FakeDetailBackend()
        ) { LocalTime.NOON }
        rule.setContent {
            FontScale(scale) {
                SettingsTheme(AppSettings()) {
                    ExploreRoute({ opened += it }, viewModel = viewModel)
                }
            }
        }
    }

    @Test
    fun cardsOpenAndToggleTheHeart() {
        show()
        rule.onNodeWithText("Analog clock").performClick()
        rule.onNodeWithContentDescription("Add Analog clock to favourites").performClick()
        rule.waitForIdle()
        assertEquals(listOf(CLOCK.id), opened)
        assertEquals(listOf(CLOCK.id), library.favouriteWidgets.value)
    }

    @Test
    fun searchAndFiltersHaveEmptyStates() {
        show()
        rule.onNodeWithText("Search widgets").performTextInput("weather")
        rule.onNodeWithText("No widgets match").assertExists()
        rule.onNodeWithText("Search widgets").performTextClearance()
        rule.onNodeWithText("Pro").performClick()
        rule.onNodeWithText("Nothing here yet").assertExists()
        rule.onNodeWithText("Free and Pro").performClick()
        rule.onNodeWithText("Clocks").performClick()
        rule.onNodeWithText("Analog clock").assertExists()
        rule.onNodeWithText("bat-bat0").assertDoesNotExist()
        rule.onNodeWithText("Battery").performClick()
        rule.onNodeWithText("bat-bat0").assertExists()
        rule.onNodeWithText("All").performClick()
        rule.onNodeWithText("Analog clock").assertExists()
    }

    @Test
    fun itemsHaveLabelsAndLargeTouchTargets() {
        show(1f)
        rule.assertAccessible(rule.density.density)
    }

    @Test
    fun itemsStayAccessibleWithLargeText() {
        show(LARGE_FONT)
        rule.assertAccessible(rule.density.density)
    }

    @Test
    @Config(qualifiers = SPLIT_SCREEN)
    fun itemsFitASplitScreenWindow() {
        show()
        rule.assertAccessible(rule.density.density)
    }

    @Test
    @Config(qualifiers = WIDE_SHORT)
    fun itemsFitTheWidestShortWindow() {
        show()
        rule.assertAccessible(rule.density.density)
    }
}
