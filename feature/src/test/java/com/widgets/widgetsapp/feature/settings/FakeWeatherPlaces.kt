package com.widgets.widgetsapp.feature.settings

import com.widgets.widgetsapp.core.data.settings.SettingsRepository
import com.widgets.widgetsapp.core.data.weather.CityResult
import com.widgets.widgetsapp.core.data.weather.WeatherPlaceRepository
import com.widgets.widgetsapp.core.data.weather.WeatherPlaceState
import com.widgets.widgetsapp.core.network.weather.RoundedLocation
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory [WeatherPlaceRepository]: [known] cities resolve; [fixAvailable] gives a fix. */
class FakeWeatherPlaces(
    private val settings: SettingsRepository,
    var known: Set<String> = setOf("Pune"),
    var fixAvailable: Boolean = true,
    var lookupFails: Boolean = false
) : WeatherPlaceRepository {
    override val state = MutableStateFlow(WeatherPlaceState())

    override suspend fun current(): RoundedLocation? = null

    override suspend fun saveCity(city: String): CityResult {
        val text = city.trim()
        settings.setDefaultCity(text)
        val found = text in known
        state.value = state.value.copy(cityFound = found)
        return when {
            text.isEmpty() -> CityResult.CLEARED
            lookupFails -> CityResult.UNAVAILABLE
            found -> CityResult.SAVED
            else -> CityResult.NOT_FOUND
        }
    }

    override suspend fun setUseDevice(on: Boolean): Boolean {
        state.value = state.value.copy(useDevice = on, deviceFound = on && fixAvailable)
        return state.value.deviceFound
    }

    override suspend fun markAsked() {
        state.value = state.value.copy(asked = true)
    }

    override suspend fun refreshDevice(): Boolean = state.value.deviceFound
}
