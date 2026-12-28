package com.widgets.widgetsapp.core.network.weather

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Reads Locationforecast 2.0 `compact` (#150). `compact` has no daily high and low, so they come
 * from the instant temperatures grouped by local day in [zone]. A day's symbol is the one for the
 * entry nearest local noon. Returns null when the body has no usable timeseries.
 *
 * With [now] (#154: a cached body is read again hours later), "current" is the last entry at or
 * before [now], and the days start at [now]'s local date; without it, the first entry and day.
 */
object MetNoParser {
    const val DAYS = 3
    private val NOON: LocalTime = LocalTime.NOON

    private class Entry(val time: ZonedDateTime, val temperature: Double, val symbol: String?)

    fun parse(body: String, zone: ZoneId, now: Instant? = null): WeatherReport? {
        val series = runCatching {
            Json.parseToJsonElement(body).jsonObject["properties"]?.jsonObject
                ?.get("timeseries")?.jsonArray
        }.getOrNull() ?: return null
        val all = series.mapNotNull { entry(it.jsonObject, zone) }
        val today = now?.atZone(zone)?.toLocalDate()
        val entries = if (today ==
            null
        ) {
            all
        } else {
            all.filter { !it.time.toLocalDate().isBefore(today) }
        }
        val first = now?.let { n -> entries.lastOrNull { !it.time.toInstant().isAfter(n) } }
            ?: entries.firstOrNull()
        val days = entries.groupBy { it.time.toLocalDate() }.entries.take(DAYS).map { (date, day) ->
            val noon = day.filter { it.symbol != null }.minByOrNull {
                abs(it.time.toLocalTime().toSecondOfDay() - NOON.toSecondOfDay())
            }
            DayForecast(
                date,
                day.maxOf { it.temperature },
                day.minOf { it.temperature },
                noon?.symbol ?: UNKNOWN
            )
        }
        return first?.let { WeatherReport(it.temperature, it.symbol ?: UNKNOWN, days) }
    }

    private fun entry(o: JsonObject, zone: ZoneId): Entry? {
        val time = o["time"]?.jsonPrimitive?.contentOrNull
            ?.let { runCatching { Instant.parse(it) }.getOrNull() }
        val data = o["data"]?.jsonObject
        val temperature = data?.get("instant")?.jsonObject?.get("details")?.jsonObject
            ?.get("air_temperature")?.jsonPrimitive?.doubleOrNull
        if (time == null || temperature == null) return null
        val symbol = PERIODS.firstNotNullOfOrNull { period ->
            data[period]?.jsonObject?.get("summary")?.jsonObject?.get("symbol_code")
                ?.jsonPrimitive?.contentOrNull
        }
        return Entry(time.atZone(zone), temperature, symbol)
    }

    const val UNKNOWN = "unknown"
    private val PERIODS = listOf("next_1_hours", "next_6_hours", "next_12_hours")
}
