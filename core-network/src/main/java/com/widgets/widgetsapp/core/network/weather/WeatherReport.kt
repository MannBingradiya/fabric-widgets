package com.widgets.widgetsapp.core.network.weather

import java.time.LocalDate

/**
 * What the weather widgets show, in Celsius (units are converted at display). [symbol] is MET
 * Norway's `symbol_code`, for example `partlycloudy_day`.
 */
data class WeatherReport(val temperatureC: Double, val symbol: String, val days: List<DayForecast>)

/** One local calendar day: high and low from the hourly temperatures, and its midday symbol. */
data class DayForecast(val date: LocalDate, val highC: Double, val lowC: Double, val symbol: String)
