package com.widgets.widgetsapp.core.data.weather

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.widgets.widgetsapp.core.data.settings.DataStoreSettingsRepository
import com.widgets.widgetsapp.core.network.weather.RoundedLocation
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** #152: city and device places, the switch, a withdrawn permission, and storage errors. */
class WeatherPlacesTest {
    private val store = MemoryStore()
    private val settings = DataStoreSettingsRepository(store)
    private var city: LatLon? = LatLon(18.5204, 73.8567)
    private var fix: DeviceFix = DeviceFix.Found(LatLon(19.0760, 72.8777))
    private val places = WeatherPlaces(store, settings, { city }, { fix })

    @Test
    fun aFoundCityIsStoredRoundedAndUsed(): Unit = runBlocking {
        assertNull(places.current())
        assertEquals(CityResult.SAVED, places.saveCity("  Pune "))
        assertEquals("Pune", settings.settings.first().defaultCity)
        assertEquals(RoundedLocation.of(18.5, 73.9), places.current())
        assertTrue(places.state.first().cityFound)
    }

    @Test
    fun anUnknownCityDropsTheOldPlaceAndAnEmptyOneClears(): Unit = runBlocking {
        places.saveCity("Pune")
        city = null
        assertEquals(CityResult.NOT_FOUND, places.saveCity("Nowhere"))
        assertNull(places.current())
        city = LatLon(18.5, 73.8)
        places.saveCity("Pune")
        assertEquals(CityResult.CLEARED, places.saveCity(" "))
        assertNull(places.current())
        assertEquals("", settings.settings.first().defaultCity)
    }

    @Test
    fun aFailedLookupKeepsTheTextAndDropsTheOldPlace(): Unit = runBlocking {
        places.saveCity("Pune")
        val failing = WeatherPlaces(store, settings, { throw GeocoderUnavailable("down") }, { fix })
        assertEquals(CityResult.UNAVAILABLE, failing.saveCity("Mumbai"))
        assertEquals("Mumbai", settings.settings.first().defaultCity)
        assertNull(failing.current())
    }

    @Test
    fun theDevicePlaceWinsWhileTheSwitchIsOn(): Unit = runBlocking {
        places.saveCity("Pune")
        assertTrue(places.setUseDevice(true))
        assertEquals(RoundedLocation.of(19.1, 72.9), places.current())
        val on = places.state.first()
        assertTrue(on.useDevice && on.deviceFound)
        assertFalse(places.setUseDevice(false))
        assertEquals(RoundedLocation.of(18.5, 73.9), places.current())
        assertFalse(places.state.first().deviceFound) // the fix is dropped when switched off
    }

    @Test
    fun refreshKeepsTheLastFixWhenNoneIsAvailable(): Unit = runBlocking {
        assertFalse(places.refreshDevice()) // switch off: no fix taken
        places.setUseDevice(true)
        fix = DeviceFix.Unavailable
        assertFalse(places.refreshDevice())
        assertEquals(RoundedLocation.of(19.1, 72.9), places.current())
    }

    @Test
    fun aWithdrawnPermissionTurnsTheSwitchOff(): Unit = runBlocking {
        places.saveCity("Pune")
        places.setUseDevice(true)
        fix = DeviceFix.NoPermission
        assertFalse(places.refreshDevice())
        val state = places.state.first()
        assertFalse(state.useDevice || state.deviceFound)
        assertEquals(RoundedLocation.of(18.5, 73.9), places.current())
    }

    @Test
    fun theAskedFlagIsKept(): Unit = runBlocking {
        assertFalse(places.state.first().asked)
        places.markAsked()
        assertTrue(places.state.first().asked)
    }

    @Test
    fun storageErrorsAreHandled(): Unit = runBlocking {
        val broken =
            WeatherPlaces(BrokenStore, DataStoreSettingsRepository(BrokenStore), { city }, { fix })
        assertEquals(WeatherPlaceState(), broken.state.first())
        assertNull(broken.current())
        assertThrows(IOException::class.java) { runBlocking { broken.markAsked() } }
    }

    @Test
    fun theStartRefreshSkipsStorageErrors(): Unit = runBlocking {
        places.setUseDevice(true)
        assertTrue(places.refreshOnStart())
        val readOnly = ReadOnlyStore(store.data.first()) // switch on, writes fail
        assertFalse(WeatherPlaces(readOnly, settings, { city }, { fix }).refreshOnStart())
    }

    @Test
    fun coordinatesAreNeverPrinted() {
        assertFalse(LatLon(18.52, 73.85).toString().contains("18"))
    }

    private class MemoryStore : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = state

        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences
        ): Preferences = transform(state.value).also { state.value = it }
    }

    private class ReadOnlyStore(prefs: Preferences) : DataStore<Preferences> {
        override val data: Flow<Preferences> = MutableStateFlow(prefs)

        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences
        ): Preferences = throw IOException("read-only")
    }

    private object BrokenStore : DataStore<Preferences> {
        override val data: Flow<Preferences> = flow { throw IOException("disk") }

        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences
        ): Preferences = throw IOException("disk")
    }
}
