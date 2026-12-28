package com.widgets.widgetsapp.core.network.weather

import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * A `compact` body in the shape docs.api.met.no documents (GeoJSON Feature, properties.timeseries,
 * instant details, next_1/6/12_hours summaries). Hand-made test data, not a recorded response.
 */
object MetNoFixture {
    /** UTC start of the series. */
    val START: Instant = Instant.parse("2026-03-17T18:00:00Z")

    /** Hourly for [hours] hours from [START]; temperature = 20 + (hour of series % 12). */
    fun body(hours: Int = 72, symbolEvery: Int = 1): String {
        val entries = (0 until hours).joinToString(",") { h ->
            val time = START.plus(h.toLong(), ChronoUnit.HOURS)
            val symbol = if (h % symbolEvery == 0) {
                ""","next_1_hours":{"summary":{"symbol_code":"${symbol(
                    h
                )}"},"details":{"precipitation_amount":0.0}}"""
            } else {
                ""
            }
            """{"time":"$time","data":{"instant":{"details":{"air_temperature":${20 + h % 12}.0,"wind_speed":3.1}}$symbol}}"""
        }
        return """{"type":"Feature","geometry":{"type":"Point","coordinates":[72.8,18.9,5]},""" +
            """"properties":{"meta":{"updated_at":"2026-03-17T17:30:00Z",""" +
            """"units":{"air_temperature":"celsius"}},""" +
            """"timeseries":[$entries]}}"""
    }

    fun symbol(hour: Int): String = if (hour % 2 == 0) "clearsky_day" else "partlycloudy_day"
}
