package com.widgets.widgetsapp.feature.home

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.core.data.settings.AppearanceMode
import com.widgets.widgetsapp.core.data.settings.ThemeMaterial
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
class HomeScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val went = mutableListOf<Any>()
    private val nav = ShellNav(
        openDetail = { went += it },
        openPreset = { went += it },
        openSettings = { went += "settings" }
    )
    private val library = FakeLibraryRepository()

    private fun showRoute(scale: Float = 1f) {
        val viewModel = HomeViewModel(
            FakeSettingsRepository(),
            registryOf(CLOCK),
            library,
            FakeDetailBackend()
        ) { LocalTime.NOON }
        rule.setContent {
            FontScale(scale) {
                SettingsTheme(AppSettings()) { HomeRoute(nav, viewModel = viewModel) }
            }
        }
    }

    /** Lazy rows off screen are not composed until the list scrolls to them. */
    private fun scrollTo(matcher: SemanticsMatcher) {
        rule.onNode(hasScrollAction()).performScrollToNode(matcher)
    }

    private fun showContent(content: HomeContent) = rule.setContent {
        SettingsTheme(AppSettings()) { HomeScreen(content, nav, onFavourite = { went += "heart" }) }
    }

    @Test
    fun showsThemeFeaturedAndNoPresets() {
        showRoute()
        rule.onNodeWithText("Linen · System").assertExists()
        rule.onNodeWithText("Analog clock").performClick()
        rule.onNodeWithText("Free · 2x2").assertExists()
        rule.onNodeWithContentDescription("Add Analog clock to favourites").performClick()
        rule.waitForIdle()
        assertEquals(listOf(CLOCK.id), library.favouriteWidgets.value)
        rule.onNodeWithText("Change in Settings").performClick()
        scrollTo(
            hasText(
                "No saved presets yet. With Pro, save a look from any widget's Detail page."
            )
        )
        assertEquals(listOf<Any>(CLOCK.id, "settings"), went)
    }

    @Test
    fun themeHeartAndPresetsReport() {
        val content = HomeContent(
            AppSettings(material = ThemeMaterial.DENIM, appearance = AppearanceMode.DARK),
            listOf(CLOCK),
            listOf(preset(5, name = "Night blue")),
            setOf(CLOCK.id),
            emptyMap()
        )
        showContent(content)
        rule.onNodeWithText("Denim · Dark").assertExists()
        rule.onNodeWithContentDescription("Remove Analog clock from favourites").performClick()
        scrollTo(hasText("Night blue"))
        rule.onNodeWithText("Night blue").performClick()
        assertEquals(listOf<Any>("heart", 5L), went)
    }

    @Test
    fun loadingPresetsShowASpinner() {
        showContent(HomeContent(AppSettings(), listOf(CLOCK), null, emptySet(), emptyMap()))
        scrollTo(hasContentDescription("Loading"))
        rule.onNodeWithContentDescription("Loading").assertExists()
    }

    @Test
    fun itemsHaveLabelsAndLargeTouchTargets() {
        showRoute(1f)
        rule.assertAccessible(rule.density.density)
    }

    @Test
    fun itemsStayAccessibleWithLargeText() {
        showRoute(LARGE_FONT)
        rule.assertAccessible(rule.density.density)
    }

    @Test
    @Config(qualifiers = SPLIT_SCREEN)
    fun itemsFitASplitScreenWindow() {
        showRoute()
        rule.assertAccessible(rule.density.density)
    }

    @Test
    @Config(qualifiers = WIDE_SHORT)
    fun itemsFitTheWidestShortWindow() {
        showRoute()
        rule.assertAccessible(rule.density.density)
    }
}
