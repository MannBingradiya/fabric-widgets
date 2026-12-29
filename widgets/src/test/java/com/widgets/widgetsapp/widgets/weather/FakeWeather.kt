package com.widgets.widgetsapp.widgets.weather

import com.widgets.widgetsapp.core.data.db.FabricDatabase
import com.widgets.widgetsapp.core.data.repo.WeatherRepository
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.core.data.settings.AppearanceMode
import com.widgets.widgetsapp.core.data.settings.SettingsRepository
import com.widgets.widgetsapp.core.data.settings.TemperatureUnit
import com.widgets.widgetsapp.core.data.settings.ThemeMaterial
import com.widgets.widgetsapp.core.data.weather.CityResult
import com.widgets.widgetsapp.core.data.weather.WeatherPlaceRepository
import com.widgets.widgetsapp.core.data.weather.WeatherPlaceState
import com.widgets.widgetsapp.core.network.weather.HttpResult
import com.widgets.widgetsapp.core.network.weather.MetNoClient
import com.widgets.widgetsapp.core.network.weather.RoundedLocation
import java.io.IOException
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow

/** A place source with a fixed [place]; [device] says whether it is the device place. */
class FakePlaces(
    var place: RoundedLocation? = RoundedLocation.of(21.17, 72.83),
    var device: Boolean = false
) : WeatherPlaceRepository {
    override val state = MutableStateFlow(WeatherPlaceState())

    override suspend fun current(): RoundedLocation? {
        state.value =
            WeatherPlaceState(useDevice = device, cityFound = !device, deviceFound = device)
        return place
    }

    override suspend fun saveCity(city: String) = CityResult.SAVED

    override suspend fun setUseDevice(on: Boolean) = on

    override suspend fun markAsked() = Unit

    override suspend fun refreshDevice() = false
}

class FakeSettings(city: String = "Surat", unit: TemperatureUnit = TemperatureUnit.CELSIUS) :
    SettingsRepository {
    override val settings = MutableStateFlow(AppSettings(defaultCity = city, unit = unit))

    override suspend fun setMaterial(material: ThemeMaterial) = Unit

    override suspend fun setAppearance(appearance: AppearanceMode) = Unit

    override suspend fun setUnit(unit: TemperatureUnit) {
        settings.value = settings.value.copy(unit = unit)
    }

    override suspend fun setDefaultCity(city: String) {
        settings.value = settings.value.copy(defaultCity = city)
    }
}

/**
 * A [WeatherEntryPoint] on a real [WeatherRepository] over [db]; [answer] is MET's reply (an
 * [IOException] means offline). [now] is read on every call; an empty [contact] turns requests off.
 */
class FakeWeatherDeps(
    db: FabricDatabase,
    val places: FakePlaces = FakePlaces(),
    val settingsRepo: FakeSettings = FakeSettings(),
    var now: Long = 1_000_000L,
    var answer: () -> HttpResult = { HttpResult(200, emptyMap(), BODY) },
    contact: String = "weather@example.com"
) : WeatherEntryPoint {
    var requests = 0
    private val repo = WeatherRepository(
        db.weatherDao(),
        MetNoClient({ _, _ ->
            requests++
            answer()
        }, contact),
        { now },
        { ZoneOffset.UTC },
        Dispatchers.Unconfined
    )

    override fun weather() = repo

    override fun places() = places

    override fun settings() = settingsRepo

    companion object {
        /** Two entries on one day: 21.5°, partly cloudy, then 24.0°, rain. */
        const val BODY = """{"properties":{"timeseries":[""" +
            """{"time":"2026-03-17T18:00:00Z","data":""" +
            """{"instant":{"details":{"air_temperature":21.5}},""" +
            """"next_1_hours":{"summary":{"symbol_code":"partlycloudy_night"}}}},""" +
            """{"time":"2026-03-17T19:00:00Z","data":""" +
            """{"instant":{"details":{"air_temperature":24.0}},""" +
            """"next_1_hours":{"summary":{"symbol_code":"rain"}}}}]}}"""

        fun offline(): HttpResult = throw IOException("offline")
    }
}
