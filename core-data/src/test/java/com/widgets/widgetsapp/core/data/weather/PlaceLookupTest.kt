package com.widgets.widgetsapp.core.data.weather

import android.Manifest
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowGeocoder

/** The platform geocoder and location wrappers on Robolectric's shadows (#152). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlaceLookupTest {
    private val app = RuntimeEnvironment.getApplication()

    @After
    fun resetGeocoder() = ShadowGeocoder.reset()

    @Test
    fun theGeocoderReturnsTheFirstAddress(): Unit = runBlocking {
        val geocoder = Geocoder(app)
        val pune = Address(Locale.ROOT).apply {
            latitude = 18.52
            longitude = 73.85
        }
        shadowOf(geocoder).setFromLocation(listOf(pune, Address(Locale.ROOT)))
        ShadowGeocoder.setIsPresent(true)
        val found = PlatformCityGeocoder(app) { geocoder }.find("Pune")
        assertEquals(18.52, found!!.lat, 1e-9)
        assertEquals(73.85, found.lon, 1e-9)
    }

    @Test
    fun noAddressOrAnErrorMeansNotFound(): Unit = runBlocking {
        ShadowGeocoder.setIsPresent(true)
        val empty = Geocoder(app).also { shadowOf(it).setFromLocation(emptyList()) }
        assertNull(PlatformCityGeocoder(app) { empty }.find("Nowhere"))
    }

    @Test
    fun aFailingServiceIsUnavailableNotNotFound() {
        ShadowGeocoder.setIsPresent(true)
        val failing = Geocoder(app).also { shadowOf(it).setErrorMessage("service down") }
        assertUnavailable(PlatformCityGeocoder(app) { failing })
        // realme (#152): the system geocoder threw a NullPointerException from its side.
        assertUnavailable(PlatformCityGeocoder(app) { throw NullPointerException("system") })
        assertUnavailable(PlatformCityGeocoder(app) { throw java.io.IOException("io") })
        ShadowGeocoder.setIsPresent(false)
        assertUnavailable(PlatformCityGeocoder(app))
    }

    @Test(expected = kotlinx.coroutines.CancellationException::class)
    fun cancellationIsNotSwallowed(): Unit = runBlocking {
        ShadowGeocoder.setIsPresent(true)
        PlatformCityGeocoder(app) { throw kotlinx.coroutines.CancellationException("left") }
            .find("Pune")
    }

    private fun assertUnavailable(geocoder: PlatformCityGeocoder) {
        assertThrows(GeocoderUnavailable::class.java) { runBlocking { geocoder.find("Pune") } }
    }

    @Test
    fun theModuleBuildsThePlatformLookups() {
        assertTrue(WeatherModule.cityGeocoder(app) is PlatformCityGeocoder)
        assertTrue(WeatherModule.deviceLocator(app) is PlatformDeviceLocator)
        val places = WeatherPlaces(
            MemoryPrefs(),
            com.widgets.widgetsapp.core.data.settings.DataStoreSettingsRepository(MemoryPrefs()),
            { null },
            { DeviceFix.Unavailable }
        )
        assertSame(places, WeatherModule.places(places))
    }

    @Test
    fun noPermissionMeansNoFix(): Unit = runBlocking {
        assertEquals(DeviceFix.NoPermission, PlatformDeviceLocator(app).coarse())
    }

    @Test
    fun aGrantedPermissionGivesAFixOrUnavailable(): Unit = runBlocking {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        val manager = app.getSystemService(LocationManager::class.java)
        val shadow = shadowOf(manager)
        assertEquals(DeviceFix.Unavailable, PlatformDeviceLocator(app).coarse()) // no provider on
        shadow.setProviderEnabled(LocationManager.NETWORK_PROVIDER, true)
        shadow.simulateLocation(
            Location(LocationManager.NETWORK_PROVIDER).apply {
                latitude = 19.07
                longitude = 72.87
            }
        )
        val fix = PlatformDeviceLocator(app).coarse()
        assertTrue(fix is DeviceFix.Found || fix == DeviceFix.Unavailable)
        if (fix is DeviceFix.Found) assertEquals(19.07, fix.place.lat, 1e-9)
    }

    private class MemoryPrefs : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = state

        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences
        ): Preferences = transform(state.value).also { state.value = it }
    }
}
