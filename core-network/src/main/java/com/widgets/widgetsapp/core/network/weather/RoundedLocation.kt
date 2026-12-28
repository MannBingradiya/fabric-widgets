package com.widgets.widgetsapp.core.network.weather

import java.util.Locale
import kotlin.math.roundToInt

/**
 * A place rounded to 1 decimal (about 11 km), the only precision that leaves the phone or is
 * stored (01 §11, privacy). MET Norway also asks for at most 4 decimals, for caching. Build one
 * with [of]; the raw coordinates are never kept.
 */
class RoundedLocation private constructor(private val latTenths: Int, private val lonTenths: Int) {
    val lat: Double get() = latTenths / TENTHS
    val lon: Double get() = lonTenths / TENTHS

    /** The cache key and query text, for example `"18.9,72.8"`. Never logged. */
    val key: String get() = "%.1f,%.1f".format(Locale.ROOT, lat, lon)

    override fun equals(other: Any?): Boolean =
        other is RoundedLocation && other.latTenths == latTenths && other.lonTenths == lonTenths

    override fun hashCode(): Int = 31 * latTenths + lonTenths

    /** No coordinates in logs (logging rules). */
    override fun toString(): String = "RoundedLocation(hidden)"

    companion object {
        private const val TENTHS = 10.0
        private const val MAX_LAT = 90.0
        private const val MAX_LON = 180.0

        fun of(lat: Double, lon: Double): RoundedLocation {
            require(lat in -MAX_LAT..MAX_LAT && lon in -MAX_LON..MAX_LON) { "out of range" }
            return RoundedLocation((lat * TENTHS).roundToInt(), (lon * TENTHS).roundToInt())
        }
    }
}
