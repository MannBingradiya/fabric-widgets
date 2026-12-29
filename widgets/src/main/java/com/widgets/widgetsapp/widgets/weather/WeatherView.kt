package com.widgets.widgetsapp.widgets.weather

import com.widgets.widgetsapp.core.data.repo.WeatherResult
import com.widgets.widgetsapp.core.data.settings.TemperatureUnit
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** One forecast day as a face shows it. */
data class DayView(val name: String, val icon: WeatherIcon, val high: String, val low: String)

/** What a weather face shows. */
sealed interface WeatherView {
    /** [updatedAt] is set when the data is stale: the face says when it was fetched. */
    data class Ready(
        val place: String,
        val temperature: String,
        val condition: String,
        val icon: WeatherIcon,
        val days: List<DayView>,
        val updatedAt: String?
    ) : WeatherView

    /** No place set, or no data yet. */
    data class Message(val text: String) : WeatherView
}

/** The texts a face needs from string resources. */
data class WeatherLabels(
    val noPlace: String,
    /** What to show with a place but no data yet ([WeatherWait]). */
    val waiting: String,
    val condition: (Condition) -> String
)

/** Builds a [WeatherView] from the cached report (#154). Pure, so tests need no Android. */
object WeatherViews {
    private const val FAHRENHEIT_SCALE = 9.0 / 5.0
    private const val FAHRENHEIT_OFFSET = 32

    /** Whole degrees in [unit] with a degree sign (prototype `t()`: `31°`). */
    fun degrees(celsius: Double, unit: TemperatureUnit): String {
        val value = if (unit == TemperatureUnit.FAHRENHEIT) {
            celsius * FAHRENHEIT_SCALE + FAHRENHEIT_OFFSET
        } else {
            celsius
        }
        return "${value.roundToInt()}°"
    }

    /** [place] is the city text, or the "my location" label; null when no place is set. */
    @Suppress("LongParameterList")
    fun build(
        result: WeatherResult?,
        place: String?,
        unit: TemperatureUnit,
        labels: WeatherLabels,
        zone: ZoneId,
        locale: Locale
    ): WeatherView = when {
        place == null -> WeatherView.Message(labels.noPlace)
        result == null -> WeatherView.Message(labels.waiting)
        else -> ready(result, place, unit, labels, zone, locale)
    }

    @Suppress("LongParameterList")
    private fun ready(
        result: WeatherResult,
        place: String,
        unit: TemperatureUnit,
        labels: WeatherLabels,
        zone: ZoneId,
        locale: Locale
    ): WeatherView.Ready {
        val report = result.report
        val condition = WeatherSymbols.condition(report.symbol)
        val days = report.days.map { day ->
            DayView(
                day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
                WeatherSymbols.condition(day.symbol).icon,
                degrees(day.highC, unit),
                degrees(day.lowC, unit)
            )
        }
        val updated = if (result.stale) {
            DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)
                .format(Instant.ofEpochMilli(result.fetchedAt).atZone(zone))
        } else {
            null
        }
        return WeatherView.Ready(
            place,
            degrees(report.temperatureC, unit),
            labels.condition(condition),
            condition.icon,
            days,
            updated
        )
    }
}
