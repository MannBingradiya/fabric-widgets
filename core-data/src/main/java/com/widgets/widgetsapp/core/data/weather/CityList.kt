package com.widgets.widgetsapp.core.data.weather

import java.io.IOException
import java.io.InputStream
import java.text.Normalizer
import java.util.Locale
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * [CityGeocoder] on the bundled GeoNames list (#156, CC BY 4.0): `assets/cities/cities.tsv.gzip`,
 * built by `scripts/cities/build_cities.py`. About 34,000 places with more than 15,000 people, and
 * capitals, largest first, so the first match wins. Works offline and sends nothing.
 *
 * Text matches the name or its ASCII form, ignoring case, accents and punctuation. Parts after
 * a comma narrow the match: a country code ("IN"), a country name in English or the phone's
 * language ("India"), or a state or province ("Gujarat"). The list is read for each lookup and
 * not kept: a city is looked up only when the user saves one.
 */
class BundledCityGeocoder(
    private val open: () -> InputStream,
    private val countryNames: (String) -> Set<String> = ::countryNames
) : CityGeocoder {
    override suspend fun find(city: String): LatLon? {
        val query = CityQuery.parse(city) ?: return null
        val found = try {
            withContext(Dispatchers.IO) { scan(query) }
        } catch (e: IOException) {
            throw GeocoderUnavailable("city list unreadable", e)
        }
        Timber.d("city list: %s", if (found != null) "match" else "no match")
        return found
    }

    private fun scan(query: CityQuery): LatLon? =
        GZIPInputStream(open()).bufferedReader(Charsets.UTF_8).useLines { lines ->
            val iterator = lines.iterator()
            if (!iterator.hasNext() || iterator.next() != FORMAT) throw IOException("bad header")
            iterator.asSequence()
                .mapNotNull(::row)
                .firstOrNull { query.matches(it, countryNames) }
                ?.let { LatLon(it.lat, it.lon) }
        }

    internal companion object {
        const val ASSET = "cities/cities.tsv.gzip" // not .gz: the build would unpack it
        const val FORMAT = "fabric-cities 1"
        private const val FIELDS = 7
        private const val LAT = 4
        private const val LON = 5

        /** Name, ASCII name, country, state, latitude, longitude, population; null if broken. */
        fun row(line: String): CityRow? {
            val f = line.split('\t')
            val lat = f.getOrNull(LAT)?.toDoubleOrNull()
            val lon = f.getOrNull(LON)?.toDoubleOrNull()
            return if (f.size < FIELDS || lat == null || lon == null) {
                null
            } else {
                val (name, ascii, country, state) = f
                CityRow(name, ascii, country, state, lat, lon)
            }
        }

        /** Country names a qualifier may use: English and the phone's language. */
        fun countryNames(code: String): Set<String> {
            val place = Locale.Builder().setRegion(code).build()
            return setOf(
                place.getDisplayCountry(Locale.ENGLISH),
                place.getDisplayCountry(Locale.getDefault())
            ).map(::fold).toSet()
        }

        /** Lower case, no accents, punctuation as spaces, single spaces. */
        fun fold(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(MARKS, "")
            .lowercase(Locale.ROOT)
            .replace(PUNCTUATION, " ")
            .trim()
            .replace(SPACES, " ")

        private val MARKS = Regex("\\p{Mn}+")
        private val PUNCTUATION = Regex("[\\p{P}\\p{S}]")
        private val SPACES = Regex("\\s+")
    }
}

/** One row of the bundled list (names as stored, coordinates with 2 decimals). */
internal data class CityRow(
    val name: String,
    val ascii: String,
    val country: String,
    val state: String,
    val lat: Double,
    val lon: Double
) {
    override fun toString(): String = "CityRow(hidden)"
}

/** "Name, qualifier, ..." folded for matching. */
internal class CityQuery(private val name: String, private val qualifiers: List<String>) {
    fun matches(row: CityRow, countryNames: (String) -> Set<String>): Boolean {
        if (name != BundledCityGeocoder.fold(row.name) &&
            name != BundledCityGeocoder.fold(row.ascii)
        ) {
            return false
        }
        val state = BundledCityGeocoder.fold(row.state)
        return qualifiers.all { q ->
            q == row.country.lowercase(Locale.ROOT) || q == state || q in countryNames(row.country)
        }
    }

    companion object {
        fun parse(text: String): CityQuery? {
            val parts = text.split(',').map(BundledCityGeocoder::fold).filter { it.isNotEmpty() }
            return parts.firstOrNull()?.let { CityQuery(it, parts.drop(1)) }
        }
    }
}

/**
 * The phone's geocoder first, the bundled list when it fails or finds nothing (#156). The realme
 * RMX3997's system geocoder fails every lookup (#153, #154), so there the list does the work.
 */
class FallbackCityGeocoder(private val primary: CityGeocoder, private val backup: CityGeocoder) :
    CityGeocoder {
    override suspend fun find(city: String): LatLon? {
        val first = try {
            primary.find(city)
        } catch (e: GeocoderUnavailable) {
            Timber.w(e, "phone geocoder failed; using the city list")
            null
        }
        return first ?: backup.find(city)
    }
}
