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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
    private val places = FakeWeatherPlaces(repository)
    private var refreshes = 0
    private val viewModel = SettingsViewModel(repository, renderer, places) { refreshes++ }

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
        assertEquals(1, refreshes) // the unit change redraws the weather widgets
    }

    @Test
    fun savingTheCityShowsANotice() {
        viewModel.setDefaultCity(" Pune ")
        idle()
        assertEquals("Pune", viewModel.settings.value.defaultCity)
        assertEquals(SettingsNotice.CITY_SAVED, viewModel.notice.value)
        assertEquals(1, refreshes)
    }

    @Test
    fun anUnknownCityShowsNotFound() {
        viewModel.setDefaultCity("Nowhere")
        idle()
        assertEquals(SettingsNotice.CITY_NOT_FOUND, viewModel.notice.value)
        viewModel.setDefaultCity(" ")
        idle()
        assertEquals(SettingsNotice.CITY_SAVED, viewModel.notice.value) // cleared
        places.lookupFails = true
        viewModel.setDefaultCity("Pune")
        idle()
        assertEquals(SettingsNotice.CITY_LOOKUP_FAILED, viewModel.notice.value)
        assertEquals("Pune", viewModel.settings.value.defaultCity)
    }

    @Test
    fun aGrantedPermissionTurnsDeviceLocationOn() {
        viewModel.permissionAsked()
        viewModel.permissionResult(granted = true)
        idle()
        assertTrue(viewModel.place.value.asked)
        assertTrue(viewModel.place.value.useDevice && viewModel.place.value.deviceFound)
        viewModel.stopDeviceLocation()
        idle()
        assertFalse(viewModel.place.value.useDevice)
        assertEquals(2, refreshes) // on and off both refresh the weather
    }

    @Test
    fun aDeniedPermissionKeepsTheCity() {
        viewModel.permissionResult(granted = false)
        idle()
        assertFalse(viewModel.place.value.useDevice)
        assertEquals(SettingsNotice.LOCATION_DENIED, viewModel.notice.value)
    }

    @Test
    fun recheckTurnsOffAWithdrawnPermission() {
        viewModel.useDeviceLocation()
        idle()
        viewModel.recheck(granted = true)
        idle()
        assertTrue(viewModel.place.value.useDevice)
        viewModel.recheck(granted = false)
        idle()
        assertFalse(viewModel.place.value.useDevice)
        viewModel.recheck(granted = false) // already off: nothing to do
        idle()
        assertFalse(viewModel.place.value.useDevice)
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
