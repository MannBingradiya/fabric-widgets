package com.widgets.widgetsapp.core.network.weather

import com.widgets.widgetsapp.core.network.BuildConfig
import java.io.IOException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import timber.log.Timber

/** What one fetch returned. */
sealed interface FetchResult {
    /** New data. [expiresAt] is MET's `Expires` (epoch ms, null if missing). */
    data class Fresh(val body: String, val expiresAt: Long?, val lastModified: String?) :
        FetchResult

    /** `304`: the stored data is still current until [expiresAt]. */
    data class NotModified(val expiresAt: Long?) : FetchResult

    /** No data: an HTTP error ([code]), a network error (code 0), or requests are off. */
    data class Failed(val code: Int, val reason: String) : FetchResult
}

/**
 * MET Norway Locationforecast 2.0 `compact` (#150; docs.api.met.no). Sends the identifying
 * User-Agent MET requires (`<app>/<version> <contact>`) and `If-Modified-Since` when there is a
 * stored `Last-Modified`. Only [RoundedLocation] goes out. Requests are off when [contact] is
 * blank: MET blocks generic agents, so no request is better than a blocked one.
 */
class MetNoClient(
    private val transport: HttpTransport,
    private val contact: String,
    private val baseUrl: String = BASE_URL
) {
    val enabled: Boolean get() = contact.isNotBlank()

    fun fetch(location: RoundedLocation, lastModified: String?): FetchResult = if (enabled) {
        request(location, lastModified)
    } else {
        Timber.w("weather request skipped: no metno.contact in the build")
        FetchResult.Failed(0, "no contact")
    }

    private fun request(location: RoundedLocation, lastModified: String?): FetchResult {
        val url = "$baseUrl?lat=%s&lon=%s".format(
            location.key.substringBefore(','),
            location.key.substringAfter(',')
        )
        val headers = buildMap {
            put("User-Agent", "$AGENT ${contact.trim()}")
            put("Accept", "application/json")
            lastModified?.let { put("If-Modified-Since", it) }
        }
        val result = try {
            transport.get(url, headers)
        } catch (e: IOException) {
            Timber.w(e, "weather request failed: network")
            null
        } ?: return FetchResult.Failed(0, "network")
        val expires = parseDate(result.headers["expires"])
        Timber.d("weather fetch: HTTP %d", result.code)
        return when (result.code) {
            HTTP_OK -> FetchResult.Fresh(result.body, expires, result.headers["last-modified"])
            HTTP_NOT_MODIFIED -> FetchResult.NotModified(expires)
            else -> FetchResult.Failed(result.code, "http").also {
                Timber.w("weather request failed: HTTP %d", result.code)
            }
        }
    }

    companion object {
        const val BASE_URL = "https://api.met.no/weatherapi/locationforecast/2.0/compact"
        const val AGENT = "FabricWidgets/1.0"
        private const val HTTP_OK = 200
        private const val HTTP_NOT_MODIFIED = 304

        /** The app's client, with the contact from the build (`metno.contact`). */
        fun fromBuild(): MetNoClient =
            MetNoClient(UrlConnectionTransport(), BuildConfig.METNO_CONTACT)

        /** RFC 1123 dates as in `Expires`; null when missing or unreadable. */
        fun parseDate(value: String?): Long? = value?.let {
            runCatching {
                ZonedDateTime.parse(
                    it,
                    DateTimeFormatter.RFC_1123_DATE_TIME
                ).toInstant().toEpochMilli()
            }.getOrNull()
        }
    }
}
