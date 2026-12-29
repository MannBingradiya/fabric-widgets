package com.widgets.widgetsapp.widgets.weather

import android.content.Context
import com.widgets.widgetsapp.widgets.R
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.flow.first

/**
 * What the weather widgets show now: the cached report for the current place (no request; the
 * worker fetches), in the Settings unit. The place label is the city text, or "My location" when
 * the device place is used; it is shown, never logged. With a place but no data the message
 * says why ([WeatherWait], #157).
 */
object WeatherFeed {
    suspend fun load(context: Context): WeatherView {
        val deps = WeatherEntryPoint.get(context)
        val places = deps.places()
        val place = places.current()
        val settings = deps.settings().settings.first()
        val state = places.state.first()
        val label = when {
            place == null -> null
            state.useDevice && state.deviceFound -> context.getString(R.string.weather_my_location)
            else -> settings.defaultCity
        }
        val weather = deps.weather()
        val wait = WeatherWait.of(
            enabled = weather.enabled,
            online = isOnline(context),
            failedHere = place != null && WeatherFailures.failedAt(context, place)
        )
        return WeatherViews.build(
            place?.let { weather.cached(it) },
            label,
            settings.unit,
            labels(context, wait),
            ZoneId.systemDefault(),
            Locale.getDefault()
        )
    }

    fun labels(context: Context, wait: WeatherWait = WeatherWait.LOADING) = WeatherLabels(
        noPlace = context.getString(R.string.weather_no_place),
        waiting = context.getString(wait.text),
        condition = { context.getString(conditionText(it)) }
    )

    fun updated(context: Context, time: String) = context.getString(R.string.weather_updated, time)

    private fun conditionText(condition: Condition): Int = when (condition) {
        Condition.CLEAR -> R.string.weather_clear
        Condition.MOSTLY_CLEAR -> R.string.weather_mostly_clear
        Condition.PARTLY_CLOUDY -> R.string.weather_partly_cloudy
        Condition.CLOUDY -> R.string.weather_cloudy
        Condition.FOG -> R.string.weather_fog
        Condition.LIGHT_RAIN -> R.string.weather_light_rain
        Condition.RAIN -> R.string.weather_rain
        Condition.HEAVY_RAIN -> R.string.weather_heavy_rain
        Condition.SLEET -> R.string.weather_sleet
        Condition.SNOW -> R.string.weather_snow
        Condition.THUNDER -> R.string.weather_thunder
        Condition.UNKNOWN -> R.string.weather_unknown
    }
}
