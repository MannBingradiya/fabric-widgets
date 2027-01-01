package com.widgets.widgetsapp.feature.detail

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.core.fabric.color.Material
import com.widgets.widgetsapp.feature.common.CLOCK
import com.widgets.widgetsapp.feature.common.FakeLibraryRepository
import com.widgets.widgetsapp.feature.common.FontScale
import com.widgets.widgetsapp.feature.common.LARGE_FONT
import com.widgets.widgetsapp.feature.common.SHORTCUT
import com.widgets.widgetsapp.feature.common.SPLIT_SCREEN
import com.widgets.widgetsapp.feature.common.WEATHER
import com.widgets.widgetsapp.feature.common.WIDE_SHORT
import com.widgets.widgetsapp.feature.common.assertAccessible
import com.widgets.widgetsapp.feature.common.registryOf
import com.widgets.widgetsapp.feature.common.testUnlock
import com.widgets.widgetsapp.feature.theme.SettingsTheme
import kotlinx.coroutines.runBlocking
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
    private val library = FakeLibraryRepository()
    private var backs = 0
    private var paywalls = 0
    private val unlock = testUnlock()

    private fun viewModel(id: String = CLOCK.id) = DetailViewModel(
        backend,
        library,
        registryOf(CLOCK, SHORTCUT, WEATHER),
        SavedStateHandle(mapOf(DetailViewModel.ARG_DEFINITION to id)),
        unlock
    ) { java.time.LocalTime.NOON }

    private val viewModel = viewModel()

    private fun show(vm: DetailViewModel = viewModel, scale: Float = 1f) = rule.setContent {
        FontScale(scale) {
            SettingsTheme(AppSettings()) {
                DetailRoute(onBack = { backs++ }, onPaywall = { paywalls++ }, viewModel = vm)
            }
        }
    }

    @Test
    fun proSavesAPresetUnderAName() {
        runBlocking { unlock.buy() }
        show()
        rule.onNodeWithText("Save preset").performScrollTo().performClick()
        rule.onNodeWithText("Name this preset").assertExists()
        rule.onNodeWithText("Cancel").performClick()
        rule.onNodeWithText("Name this preset").assertDoesNotExist()
        rule.onNodeWithText("Save preset").performScrollTo().performClick()
        rule.onNodeWithText("Name").performTextInput("Desk")
        rule.onNodeWithText("Save").performClick()
        rule.waitForIdle()
        assertEquals("Desk", library.presets.value.single().name)
        rule.onNodeWithText("Preset saved. Find it on Home and in Favourites.")
            .performScrollTo()
            .assertExists()
        assertEquals(0, paywalls)
    }

    @Test
    fun aBlankNameTakesTheDefault() {
        runBlocking { unlock.buy() }
        show()
        rule.onNodeWithText("Save preset").performScrollTo().performClick()
        rule.onNodeWithText("Save").performClick()
        rule.waitForIdle()
        assertEquals("My Ivory", library.presets.value.single().name)
        assertEquals("linen", presetName(CustomiseState(presetKey = "no-such-preset")))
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
        rule.waitForIdle()
        assertEquals(1, paywalls)
        rule.onNodeWithText("Add to home screen").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals("BLANKET", backend.pins.single().stitch)
        rule.onNodeWithText("Confirm on the home screen to add the widget.").assertExists()
    }

    @Test
    fun headerShowsTheNameTogglesTheHeartAndGoesBack() {
        show()
        rule.onNodeWithText("Analog clock").assertExists()
        rule.onNodeWithContentDescription("Add Analog clock to favourites").performClick()
        rule.waitForIdle()
        assertEquals(listOf(CLOCK.id), library.favouriteWidgets.value)
        rule.onNodeWithContentDescription("Remove Analog clock from favourites").assertExists()
        rule.onNodeWithText("Back").performClick()
        assertEquals(1, backs)
    }

    @Test
    fun weatherShowsTheMetCredit() {
        show(viewModel(WEATHER.id))
        rule.onNodeWithText("Data from MET Norway").assertExists()
    }

    @Test
    fun clocksShowNoWeatherCredit() {
        show()
        rule.onNodeWithText("Data from MET Norway").assertDoesNotExist()
    }

    @Test
    fun unknownDefinitionSaysSoAndGoesBack() {
        show(viewModel("gone-0"))
        rule.onNodeWithText("Widget not available").assertExists()
        rule.onNodeWithText("Back").performClick()
        assertEquals(1, backs)
    }

    @Test
    fun appShortcutShowsTheAppRowAndAsksForAnApp() {
        show(viewModel(SHORTCUT.id))
        rule.onNodeWithText("Choose app").performScrollTo().performClick()
        rule.onNodeWithText("Choose an app").assertExists()
        rule.onNodeWithText("No apps found.").assertExists()
        rule.onNodeWithText("Cancel").performClick()
        rule.onNodeWithText("Choose an app").assertDoesNotExist()
        rule.onNodeWithText("Add to home screen").performScrollTo().performClick()
        rule.onNodeWithText("Choose an app first.").performScrollTo().assertExists()
    }

    @Test
    fun itemsHaveLabelsAndLargeTouchTargets() {
        show(scale = 1f)
        rule.assertAccessible(rule.density.density)
    }

    @Test
    fun itemsStayAccessibleWithLargeText() {
        show(scale = LARGE_FONT)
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
