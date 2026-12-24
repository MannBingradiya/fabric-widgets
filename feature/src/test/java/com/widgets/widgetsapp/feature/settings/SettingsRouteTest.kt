package com.widgets.widgetsapp.feature.settings

import androidx.activity.ComponentActivity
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
import com.widgets.widgetsapp.feature.theme.SettingsTheme
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsRouteTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val repository = FakeSettingsRepository()
    private val viewModel = SettingsViewModel(
        repository,
        FabricRenderer(FabricEngine(), FabricRenderer.defaultCacheBytes(), Dispatchers.Unconfined)
    )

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
        rule.onNodeWithText("Clear cached fabric images").performScrollTo().performClick()
        rule.onNodeWithText("Cached fabric images cleared").assertExists()
    }
}
