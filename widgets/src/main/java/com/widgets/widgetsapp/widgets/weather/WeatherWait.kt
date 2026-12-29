package com.widgets.widgetsapp.widgets.weather

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.annotation.StringRes
import com.widgets.widgetsapp.core.network.weather.RoundedLocation
import com.widgets.widgetsapp.widgets.R

/**
 * Why a placed weather widget has a place but no data yet (#157). Each says what happens next,
 * in place of a bare "Weather unavailable".
 */
enum class WeatherWait(@StringRes val text: Int) {
    /** The first fetch for this place has not finished. */
    LOADING(R.string.weather_loading),

    /** No network: the worker waits for one. */
    OFFLINE(R.string.weather_offline),

    /** The last fetch for this place failed; the worker retries with backoff. */
    RETRYING(R.string.weather_retrying),

    /** The build has no `metno.contact`, so no request is ever sent. */
    NOT_SET_UP(R.string.weather_not_set_up);

    companion object {
        /** In order: no contact, no network, a failed fetch for [place], else loading. */
        fun of(enabled: Boolean, online: Boolean, failedHere: Boolean): WeatherWait = when {
            !enabled -> NOT_SET_UP
            !online -> OFFLINE
            failedHere -> RETRYING
            else -> LOADING
        }
    }
}

/**
 * The place whose last fetch failed, kept so a widget can say "retrying" rather than "loading"
 * after a process restart. Only the rounded place key is stored, on the phone, never logged.
 */
object WeatherFailures {
    private const val FILE = "weather_status"
    private const val FAILED = "failed_place"

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun record(context: Context, place: RoundedLocation, fresh: Boolean) {
        prefs(context).edit().apply {
            if (fresh) remove(FAILED) else putString(FAILED, place.key)
        }.apply()
    }

    fun failedAt(context: Context, place: RoundedLocation): Boolean =
        prefs(context).getString(FAILED, null) == place.key
}

/** True when the active network can reach the internet (ACCESS_NETWORK_STATE, allowed). */
fun isOnline(context: Context): Boolean {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    val caps = manager?.getNetworkCapabilities(manager.activeNetwork)
    return caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
}
