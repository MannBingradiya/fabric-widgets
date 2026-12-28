package com.widgets.widgetsapp.widgets.weather

/** The prototype's four weather icons (`WXI`: sun, pc, cloud, rain). */
enum class WeatherIcon { SUN, PARTLY, CLOUD, RAIN }

/** The condition words a face shows; the text comes from string resources. */
enum class Condition(val icon: WeatherIcon) {
    CLEAR(WeatherIcon.SUN),
    MOSTLY_CLEAR(WeatherIcon.PARTLY),
    PARTLY_CLOUDY(WeatherIcon.PARTLY),
    CLOUDY(WeatherIcon.CLOUD),
    FOG(WeatherIcon.CLOUD),
    LIGHT_RAIN(WeatherIcon.RAIN),
    RAIN(WeatherIcon.RAIN),
    HEAVY_RAIN(WeatherIcon.RAIN),
    SLEET(WeatherIcon.RAIN),
    SNOW(WeatherIcon.CLOUD),
    THUNDER(WeatherIcon.RAIN),
    UNKNOWN(WeatherIcon.CLOUD)
}

/**
 * MET Norway `symbol_code` (for example `lightrainshowers_day`) to a [Condition]. The prototype
 * has no night or snow icons, so night symbols use the day icon and snow uses the cloud.
 */
object WeatherSymbols {
    private val SUFFIX = Regex("_(day|night|polartwilight)$")

    fun condition(symbol: String): Condition {
        val base = symbol.replace(SUFFIX, "")
        return EXACT[base] ?: CONTAINS.firstOrNull { (part, _) -> part in base }?.second
            ?: Condition.UNKNOWN
    }

    private val EXACT = mapOf(
        "clearsky" to Condition.CLEAR,
        "fair" to Condition.MOSTLY_CLEAR,
        "partlycloudy" to Condition.PARTLY_CLOUDY,
        "cloudy" to Condition.CLOUDY,
        "fog" to Condition.FOG
    )

    // Order matters: "lightsleetshowersandthunder" is thunder, "heavysnow" is snow.
    private val CONTAINS = listOf(
        "thunder" to Condition.THUNDER,
        "sleet" to Condition.SLEET,
        "snow" to Condition.SNOW,
        "lightrain" to Condition.LIGHT_RAIN,
        "heavyrain" to Condition.HEAVY_RAIN,
        "rain" to Condition.RAIN
    )
}
