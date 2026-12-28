package com.widgets.widgetsapp.core.data.weather

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.LocationManager
import android.os.Build
import androidx.annotation.RequiresApi
import java.io.IOException
import java.util.Locale
import java.util.Optional
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

/** Coordinates as the platform gives them; rounded before anything stores or sends them. */
data class LatLon(val lat: Double, val lon: Double) {
    /** No coordinates in logs. */
    override fun toString(): String = "LatLon(hidden)"
}

/** The lookup service failed (none on the device, an error, a timeout): not a "no match". */
class GeocoderUnavailable(message: String, cause: Throwable? = null) : IOException(message, cause)

/** City text to coordinates (04 §3: manual city). Null when there is no match. */
fun interface CityGeocoder {
    /** @throws GeocoderUnavailable when the lookup itself fails. */
    suspend fun find(city: String): LatLon?
}

/** One coarse foreground fix (04 §3: "Use my location"). */
fun interface DeviceLocator {
    suspend fun coarse(): DeviceFix
}

sealed interface DeviceFix {
    data class Found(val place: LatLon) : DeviceFix

    data object NoPermission : DeviceFix

    data object Unavailable : DeviceFix
}

/** [CityGeocoder] on the platform `Geocoder` (no Play Services library, #152). */
class PlatformCityGeocoder(
    context: Context,
    private val make: () -> Geocoder = { Geocoder(context, Locale.getDefault()) }
) : CityGeocoder {
    override suspend fun find(city: String): LatLon? {
        val address = try {
            lookup(city)
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception
        ) {
            // realme (#152): the system geocoder can throw a NullPointerException from its side.
            throw if (e is CancellationException || e is GeocoderUnavailable) {
                e
            } else {
                GeocoderUnavailable("geocoder failed", e)
            }
        }
        return address?.let { LatLon(it.latitude, it.longitude) }
    }

    private suspend fun lookup(city: String): Address? {
        if (!Geocoder.isPresent()) throw GeocoderUnavailable("no geocoder on this device")
        val geocoder = make()
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(TIMEOUT_MILLIS) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocationName(city, 1, listener(cont))
                }
            } ?: throw GeocoderUnavailable("geocoder timed out")
        } else {
            withContext(Dispatchers.IO) { legacyFind(geocoder, city) }
        }
        return result.orElse(null)
    }

    /** Wraps the API 33 listener; [Optional] carries "no match" through the null timeout. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun listener(cont: CancellableContinuation<Optional<Address>>) =
        object : Geocoder.GeocodeListener {
            override fun onGeocode(addresses: MutableList<Address>) {
                cont.resume(Optional.ofNullable(addresses.firstOrNull()))
            }

            override fun onError(errorMessage: String?) {
                cont.resumeWithException(GeocoderUnavailable("geocoder error"))
            }
        }

    @Suppress("DEPRECATION") // The only geocoder call below API 33.
    private fun legacyFind(geocoder: Geocoder, city: String): Optional<Address> =
        Optional.ofNullable(geocoder.getFromLocationName(city, 1)?.firstOrNull())

    private companion object {
        const val TIMEOUT_MILLIS = 15_000L
    }
}

/**
 * [DeviceLocator] on the platform `LocationManager`: one current fix from the fused provider (or
 * the network provider), else the last known one. Foreground only: it is called while the app is
 * open (#152); there is no background location.
 */
class PlatformDeviceLocator(private val context: Context) : DeviceLocator {
    override suspend fun coarse(): DeviceFix {
        val granted = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val fix = if (granted) locate() else DeviceFix.NoPermission
        Timber.d("coarse fix: %s", fix::class.simpleName)
        return fix
    }

    private suspend fun locate(): DeviceFix = try {
        val manager = context.getSystemService(LocationManager::class.java)
        val provider = listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .firstOrNull { manager.isProviderEnabled(it) }
        val location =
            provider?.let { current(manager, it) ?: manager.getLastKnownLocation(it) }
        location?.let { DeviceFix.Found(LatLon(it.latitude, it.longitude)) }
            ?: DeviceFix.Unavailable
    } catch (e: SecurityException) {
        Timber.w(e, "location permission withdrawn")
        DeviceFix.NoPermission
    }

    @Suppress("MissingPermission") // Checked in coarse(); a withdrawal throws SecurityException.
    private suspend fun current(manager: LocationManager, provider: String) =
        withTimeoutOrNull(TIMEOUT_MILLIS) {
            suspendCancellableCoroutine { cont ->
                manager.getCurrentLocation(provider, null, context.mainExecutor) { cont.resume(it) }
            }
        }

    private companion object {
        const val TIMEOUT_MILLIS = 15_000L
    }
}
