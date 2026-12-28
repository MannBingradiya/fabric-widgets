@file:Suppress("MagicNumber") // the prototype's sample weather (WXD)

package com.widgets.widgetsapp.widgets.weather

import com.widgets.widgetsapp.core.data.repo.WeatherResult
import com.widgets.widgetsapp.core.data.settings.TemperatureUnit
import com.widgets.widgetsapp.core.network.weather.DayForecast
import com.widgets.widgetsapp.core.network.weather.WeatherReport
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

/**
 * The previews' sample weather, from the prototype (`WXD`: 31°, partly cloudy; 33/24 clear,
 * 32/25 partly cloudy, 30/24 rain; city "Surat"). Previews never show the user's place or data.
 */
object WeatherSample {
    const val PLACE = "Surat"

    fun report(today: LocalDate) = WeatherReport(
        31.0,
        "partlycloudy_day",
        listOf(
            DayForecast(today, 33.0, 24.0, "clearsky_day"),
            DayForecast(today.plusDays(1), 32.0, 25.0, "partlycloudy_day"),
            DayForecast(today.plusDays(2), 30.0, 24.0, "rain")
        )
    )

    fun view(today: LocalDate, labels: WeatherLabels, locale: Locale): WeatherView =
        WeatherViews.build(
            WeatherResult(report(today), 0L, stale = false),
            PLACE,
            TemperatureUnit.CELSIUS,
            labels,
            ZoneOffset.UTC,
            locale
        )
}
