package com.widgets.widgetsapp.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.core.data.settings.AppearanceMode
import com.widgets.widgetsapp.core.data.settings.SettingsRepository
import com.widgets.widgetsapp.core.data.settings.TemperatureUnit
import com.widgets.widgetsapp.core.data.settings.ThemeMaterial
import com.widgets.widgetsapp.core.data.weather.CityResult
import com.widgets.widgetsapp.core.data.weather.WeatherPlaceRepository
import com.widgets.widgetsapp.core.data.weather.WeatherPlaceState
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import com.widgets.widgetsapp.widgets.weather.WeatherRefresher
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber

/** One-off results shown under the controls. */
enum class SettingsNotice {
    CITY_SAVED,
    CITY_NOT_FOUND,

    /** The city lookup failed; the text is kept, the place is set on a later save. */
    CITY_LOOKUP_FAILED,
    CACHE_CLEARED,

    /** The permission was denied: weather keeps using the default city. */
    LOCATION_DENIED
}

/** Settings (04 §2): theme, units, default city, weather location, cache clear. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val renderer: FabricRenderer,
    private val places: WeatherPlaceRepository,
    private val weather: WeatherRefresher
) : ViewModel() {
    val settings: StateFlow<AppSettings> =
        repository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val place: StateFlow<WeatherPlaceState> =
        places.state.stateIn(viewModelScope, SharingStarted.Eagerly, WeatherPlaceState())

    private val _notice = MutableStateFlow<SettingsNotice?>(null)
    val notice: StateFlow<SettingsNotice?> = _notice.asStateFlow()

    fun setMaterial(material: ThemeMaterial) = save("material") { repository.setMaterial(material) }

    fun setAppearance(appearance: AppearanceMode) =
        save("appearance") { repository.setAppearance(appearance) }

    fun setUnit(unit: TemperatureUnit) = save("unit") {
        repository.setUnit(unit)
        weather.refresh() // the widgets redraw in the new unit
    }

    /** Saves the city and looks up its place (04 §3: the default weather location). */
    fun setDefaultCity(city: String) = save("city") {
        _notice.value = when (places.saveCity(city)) {
            CityResult.NOT_FOUND -> SettingsNotice.CITY_NOT_FOUND
            CityResult.UNAVAILABLE -> SettingsNotice.CITY_LOOKUP_FAILED
            CityResult.SAVED, CityResult.CLEARED -> SettingsNotice.CITY_SAVED
        }
        weather.refresh()
    }

    /** "Use my location" with the permission granted: store a fresh coarse fix if one comes. */
    fun useDeviceLocation() = save("location on") {
        places.setUseDevice(true)
        weather.refresh()
    }

    fun stopDeviceLocation() = save("location off") {
        places.setUseDevice(false)
        weather.refresh()
    }

    /** The system dialog is about to show. */
    fun permissionAsked() = save("location asked") { places.markAsked() }

    fun permissionResult(granted: Boolean) {
        Timber.i("location permission granted=%b", granted)
        if (granted) useDeviceLocation() else _notice.value = SettingsNotice.LOCATION_DENIED
    }

    /** Back on screen (for example from system settings): a withdrawn permission turns it off. */
    fun recheck(granted: Boolean) {
        if (!granted && place.value.useDevice) stopDeviceLocation()
    }

    /** Drops the cached fabric bakes; widgets bake again on their next update. */
    fun clearCache() {
        Timber.i("settings: clear bake cache")
        renderer.clear()
        _notice.value = SettingsNotice.CACHE_CLEARED
    }

    private fun save(what: String, block: suspend () -> Unit) {
        Timber.v("settings save %s", what)
        viewModelScope.launch {
            try {
                block()
            } catch (e: IOException) {
                Timber.e(e, "settings save %s failed", what)
            }
        }
    }
}
