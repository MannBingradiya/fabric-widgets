package com.widgets.widgetsapp.feature.settings

import android.os.Looper
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.core.data.settings.AppearanceMode
import com.widgets.widgetsapp.core.data.settings.TemperatureUnit
import com.widgets.widgetsapp.core.data.settings.ThemeMaterial
import com.widgets.widgetsapp.core.fabric.color.Appearance
import com.widgets.widgetsapp.core.fabric.color.ColorRequest
import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import com.widgets.widgetsapp.core.fabric.engine.FabricEngine
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import com.widgets.widgetsapp.core.fabric.engine.FabricSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsViewModelTest {
    private val repository = FakeSettingsRepository()
    private val renderer =
        FabricRenderer(FabricEngine(), FabricRenderer.defaultCacheBytes(), Dispatchers.Unconfined)
    private val viewModel = SettingsViewModel(repository, renderer)

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test
    fun choicesAreSavedAndShown() {
        viewModel.setMaterial(ThemeMaterial.DENIM)
        viewModel.setAppearance(AppearanceMode.DARK)
        viewModel.setUnit(TemperatureUnit.FAHRENHEIT)
        idle()
        assertEquals(
            AppSettings(ThemeMaterial.DENIM, AppearanceMode.DARK, TemperatureUnit.FAHRENHEIT),
            viewModel.settings.value
        )
        assertNull(viewModel.notice.value)
    }

    @Test
    fun savingTheCityShowsANotice() {
        viewModel.setDefaultCity(" Pune ")
        idle()
        assertEquals("Pune", viewModel.settings.value.defaultCity)
        assertEquals(SettingsNotice.CITY_SAVED, viewModel.notice.value)
    }

    @Test
    fun clearCacheDropsBakes() = runBlocking {
        val ivory = ColorRequest(FabricPresets.byKey("ivory")!!, Appearance.LIGHT)
        val spec = FabricSpec(ivory, 200, 120, 2f, "w1")
        renderer.bake(spec)
        assertNotNull(renderer.cached(spec))
        viewModel.clearCache()
        assertNull(renderer.cached(spec))
        assertEquals(SettingsNotice.CACHE_CLEARED, viewModel.notice.value)
    }

    @Test
    fun failedWriteKeepsTheOldValue() {
        repository.failWrites = true
        viewModel.setUnit(TemperatureUnit.FAHRENHEIT)
        viewModel.setDefaultCity("Pune")
        idle()
        assertEquals(AppSettings(), viewModel.settings.value)
        assertNull(viewModel.notice.value)
    }
}
