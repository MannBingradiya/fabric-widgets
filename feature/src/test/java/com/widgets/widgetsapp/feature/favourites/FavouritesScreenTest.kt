package com.widgets.widgetsapp.feature.favourites

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.feature.common.CLOCK
import com.widgets.widgetsapp.feature.common.FakeLibraryRepository
import com.widgets.widgetsapp.feature.common.FontScale
import com.widgets.widgetsapp.feature.common.LARGE_FONT
import com.widgets.widgetsapp.feature.common.SPLIT_SCREEN
import com.widgets.widgetsapp.feature.common.WIDE_SHORT
import com.widgets.widgetsapp.feature.common.assertAccessible
import com.widgets.widgetsapp.feature.common.preset
import com.widgets.widgetsapp.feature.common.registryOf
import com.widgets.widgetsapp.feature.detail.FakeDetailBackend
import com.widgets.widgetsapp.feature.settings.FakeSettingsRepository
import com.widgets.widgetsapp.feature.shell.ShellNav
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
class FavouritesScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val went = mutableListOf<Any>()
    private val nav = ShellNav({ went += it }, { went += it }, {})
    private val library = FakeLibraryRepository()

    private fun show(scale: Float = 1f) {
        val viewModel = FavouritesViewModel(
            registryOf(CLOCK),
            library,
            FakeSettingsRepository(),
            FakeDetailBackend()
        ) { LocalTime.NOON }
        rule.setContent {
            FontScale(scale) {
                SettingsTheme(AppSettings()) { FavouritesRoute(nav, viewModel = viewModel) }
            }
        }
    }

    @Test
    fun emptyLibraryShowsTheEmptyState() {
        show()
        rule.onNodeWithText("No favourites yet").assertExists()
    }

    @Test
    fun favouritesAndPresetsOpenRemoveAndDelete() {
        library.favouriteWidgets.value = listOf(CLOCK.id)
        library.presets.value = listOf(preset(3, name = "Evening"))
        show()
        rule.onNodeWithText("Analog clock").performClick()
        rule.onNodeWithText("Evening").performClick()
        assertEquals(listOf<Any>(CLOCK.id, 3L), went)
        rule.onNodeWithText("Delete").performClick()
        rule.onNodeWithText("Evening").assertDoesNotExist()
        rule.onNodeWithContentDescription("Remove Analog clock from favourites").performClick()
        rule.onNodeWithText("No favourites yet").assertExists()
    }

    @Test
    fun loadingShowsASpinner() {
        rule.setContent {
            SettingsTheme(AppSettings()) {
                FavouritesScreen(null, emptyMap(), FavouritesActions(nav, {}, {}))
            }
        }
        rule.onNodeWithContentDescription("Loading").assertExists()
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
