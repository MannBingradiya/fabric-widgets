package com.widgets.widgetsapp.feature.settings

import android.Manifest
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.core.data.settings.TemperatureUnit
import com.widgets.widgetsapp.core.data.settings.ThemeMaterial
import com.widgets.widgetsapp.core.fabric.engine.FabricEngine
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import com.widgets.widgetsapp.feature.common.FontScale
import com.widgets.widgetsapp.feature.common.LARGE_FONT
import com.widgets.widgetsapp.feature.common.SPLIT_SCREEN
import com.widgets.widgetsapp.feature.common.WIDE_SHORT
import com.widgets.widgetsapp.feature.common.assertAccessible
import com.widgets.widgetsapp.feature.theme.SettingsTheme
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsRouteTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val repository = FakeSettingsRepository()
    private val places = FakeWeatherPlaces(repository)
    private val viewModel = SettingsViewModel(
        repository,
        FabricRenderer(FabricEngine(), FabricRenderer.defaultCacheBytes(), Dispatchers.Unconfined),
        places
    ) {}

    private fun show(scale: Float = 1f) = rule.setContent {
        FontScale(scale) {
            SettingsTheme(AppSettings()) {
                SettingsRoute(onLicences = {}, viewModel = viewModel)
            }
        }
    }

    private fun location() = rule.onNode(isToggleable()).performScrollTo()

    @Test
    fun theSwitchShowsTheRationaleFirst() {
        show()
        location().performClick()
        rule.onNodeWithText("Weather where you are").assertExists()
        rule.onNodeWithText("Not now").performClick()
        rule.onNodeWithText("Weather where you are").assertDoesNotExist()
        location().performClick()
        rule.onNodeWithText("Continue").performClick()
        rule.waitForIdle()
        assertTrue(places.state.value.asked)
    }

    @Test
    fun aGrantedPermissionSwitchesStraightOnAndOff() {
        shadowOf(RuntimeEnvironment.getApplication())
            .grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        show()
        location().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Using your approximate location (about 11 km).").assertExists()
        places.fixAvailable = false
        location().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Not used. Weather uses the default city.").assertExists()
        location().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Location not available yet. Weather uses the default city.")
            .assertExists()
    }

    @Test
    fun aBlockedPermissionOffersSystemSettings() {
        places.state.value = places.state.value.copy(asked = true)
        show()
        rule.onNodeWithText(
            "Location is blocked for this app. Allow it in system settings to use it."
        ).performScrollTo().assertExists()
        rule.onNodeWithText("Open settings").performScrollTo().performClick()
        val started = shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, started.action)
        location().performClick() // blocked: the switch also goes to settings
        val again = shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, again.action)
    }

    @Test
    fun routeSavesChoicesAndShowsNotices() {
        rule.setContent {
            SettingsTheme(AppSettings()) {
                SettingsRoute(onLicences = {}, viewModel = viewModel)
            }
        }
        rule.onNodeWithText("Denim").performClick()
        rule.onNodeWithText("Fahrenheit").performClick()
        rule.onNodeWithText("Default city").performTextInput("Pune")
        rule.onNodeWithText("Save city").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(ThemeMaterial.DENIM, repository.settings.value.material)
        assertEquals(TemperatureUnit.FAHRENHEIT, repository.settings.value.unit)
        assertEquals("Pune", repository.settings.value.defaultCity)
        rule.onNodeWithText("City saved").assertExists()
        rule.onNodeWithText("Default city").performTextInput("x")
        rule.onNodeWithText("Save city").performScrollTo().performClick()
        rule.onNodeWithText(
            "City not found. Check the spelling, try a larger nearby city, or use your location."
        ).assertExists()
        places.lookupFails = true
        rule.onNodeWithText("Save city").performScrollTo().performClick()
        rule.onNodeWithText("City lookup not available right now. City saved; try again later.")
            .assertExists()
        rule.onNodeWithText("Clear cached fabric images").performScrollTo().performClick()
        rule.onNodeWithText("Cached fabric images cleared").assertExists()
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
