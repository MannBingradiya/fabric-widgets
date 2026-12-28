package com.widgets.widgetsapp.core.data.weather

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.widgets.widgetsapp.core.data.settings.SettingsRepository
import com.widgets.widgetsapp.core.network.weather.RoundedLocation
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import timber.log.Timber

/** What Settings shows about the weather place (no coordinates). */
data class WeatherPlaceState(
    val useDevice: Boolean = false,
    val cityFound: Boolean = false,
    val deviceFound: Boolean = false,
    /** The location permission was requested at least once (to tell "ask" from "blocked"). */
    val asked: Boolean = false
)

/** Result of saving the Settings city. */
enum class CityResult {
    SAVED,
    CLEARED,
    NOT_FOUND,

    /** The geocoder failed (for example the realme's with location off); try again later. */
    UNAVAILABLE
}

/** The weather place, as the app screens and workers use it (#152). */
interface WeatherPlaceRepository {
    val state: Flow<WeatherPlaceState>

    suspend fun current(): RoundedLocation?

    suspend fun saveCity(city: String): CityResult

    suspend fun setUseDevice(on: Boolean): Boolean

    suspend fun markAsked()

    suspend fun refreshDevice(): Boolean
}

/**
 * App start (#152, user decision): with "Use my location" on, each return to the app takes one
 * coarse fix. A storage error is logged and skipped: the last stored place stays in use.
 */
suspend fun WeatherPlaceRepository.refreshOnStart(): Boolean = try {
    refreshDevice()
} catch (e: IOException) {
    Timber.w(e, "weather place refresh failed")
    false
}

/**
 * The place weather is for (04 §3 "Weather location", #152). A typed city is the default and
 * needs no permission; "Use my location" stores one coarse fix taken while the app is open. Only
 * [RoundedLocation] keys are stored (in the settings DataStore), and nothing here logs a city or a
 * coordinate.
 */
class WeatherPlaces @Inject constructor(
    private val store: DataStore<Preferences>,
    private val settings: SettingsRepository,
    private val geocoder: CityGeocoder,
    private val locator: DeviceLocator
) : WeatherPlaceRepository {
    override val state: Flow<WeatherPlaceState> = data().map { p ->
        WeatherPlaceState(
            useDevice = p[USE_DEVICE] == true,
            cityFound = RoundedLocation.parse(p[CITY_PLACE]) != null,
            deviceFound = RoundedLocation.parse(p[DEVICE_PLACE]) != null,
            asked = p[ASKED] == true
        )
    }

    /** The place for weather: the device's when on and stored, else the city's, else null. */
    override suspend fun current(): RoundedLocation? {
        val p = data().first()
        val device = RoundedLocation.parse(p[DEVICE_PLACE]).takeIf { p[USE_DEVICE] == true }
        return device ?: RoundedLocation.parse(p[CITY_PLACE])
    }

    /** Saves the city text, then its place; an empty city clears both. */
    override suspend fun saveCity(city: String): CityResult {
        val text = city.trim()
        settings.setDefaultCity(text)
        if (text.isEmpty()) {
            edit { it.remove(CITY_PLACE) }
            return CityResult.CLEARED
        }
        val (result, place) = try {
            val found = geocoder.find(text)?.let { RoundedLocation.of(it.lat, it.lon) }
            (if (found != null) CityResult.SAVED else CityResult.NOT_FOUND) to found
        } catch (e: GeocoderUnavailable) {
            Timber.w(e, "weather city lookup failed")
            CityResult.UNAVAILABLE to null
        }
        // No place: the old one belongs to the old text, so it goes too.
        edit { p -> if (place != null) p[CITY_PLACE] = place.key else p.remove(CITY_PLACE) }
        Timber.i("weather city saved: %s", result)
        return result
    }

    /** Turns "Use my location" on (with a fresh fix) or off (the stored fix is dropped). */
    override suspend fun setUseDevice(on: Boolean): Boolean {
        edit { p ->
            p[USE_DEVICE] = on
            if (!on) p.remove(DEVICE_PLACE)
        }
        Timber.i("weather use device location=%b", on)
        return if (on) refreshDevice() else false
    }

    /** The permission dialog was shown once. */
    override suspend fun markAsked() {
        edit { it[ASKED] = true }
    }

    /**
     * App start and Settings: when "Use my location" is on, takes one coarse fix. A withdrawn
     * permission turns it off, so weather falls back to the city. Returns whether a fix is stored.
     */
    override suspend fun refreshDevice(): Boolean {
        if (data().first()[USE_DEVICE] != true) return false
        val fix = locator.coarse()
        edit { p ->
            when (fix) {
                is DeviceFix.Found -> p[DEVICE_PLACE] =
                    RoundedLocation.of(fix.place.lat, fix.place.lon).key
                DeviceFix.NoPermission -> {
                    p[USE_DEVICE] = false
                    p.remove(DEVICE_PLACE)
                }
                DeviceFix.Unavailable -> Unit // keep the last stored fix
            }
        }
        Timber.i("weather device place refresh: %s", fix::class.simpleName)
        return fix is DeviceFix.Found
    }

    private fun data(): Flow<Preferences> = store.data.catch { e ->
        if (e !is IOException) throw e
        Timber.w(e, "weather place read failed")
        emit(emptyPreferences())
    }

    private suspend fun edit(
        block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit
    ) {
        try {
            store.edit(block)
        } catch (e: IOException) {
            Timber.e(e, "weather place write failed")
            throw e
        }
    }

    companion object {
        internal val CITY_PLACE = stringPreferencesKey("weather_city_place")
        internal val DEVICE_PLACE = stringPreferencesKey("weather_device_place")
        internal val USE_DEVICE = booleanPreferencesKey("weather_use_device_location")
        internal val ASKED = booleanPreferencesKey("weather_location_asked")
    }
}
