package com.widgets.widgetsapp.core.data.repo

import com.widgets.widgetsapp.core.data.db.WeatherDao
import com.widgets.widgetsapp.core.data.db.WeatherSnapshotEntity
import com.widgets.widgetsapp.core.network.weather.FetchResult
import com.widgets.widgetsapp.core.network.weather.MetNoClient
import com.widgets.widgetsapp.core.network.weather.MetNoParser
import com.widgets.widgetsapp.core.network.weather.RoundedLocation
import com.widgets.widgetsapp.core.network.weather.WeatherReport
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber

/** A report and how current it is: [stale] when the last fetch failed and older data is shown. */
data class WeatherResult(val report: WeatherReport, val fetchedAt: Long, val stale: Boolean)

/**
 * Weather from MET Norway with the cache rules MET asks for (#150; docs.api.met.no HOWTO): no new
 * request before the stored `Expires` (at least [MIN_REFRESH_MILLIS] after a fetch), then
 * `If-Modified-Since`; a failed fetch serves the stored data as stale. The cache is
 * `weather_snapshot`, keyed by the rounded location; `Expires` and `Last-Modified` live inside its
 * JSON, so the schema is unchanged. Nothing here logs a location.
 */
class WeatherRepository(
    private val dao: WeatherDao,
    private val client: MetNoClient,
    private val time: TimeSource,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    @Inject
    constructor(dao: WeatherDao, time: TimeSource) : this(dao, MetNoClient.fromBuild(), time)

    /** False when the build has no `metno.contact`: no request is ever sent (#157). */
    val enabled: Boolean get() = client.enabled

    @Serializable
    private data class Stored(
        val body: String,
        val expiresAt: Long,
        val lastModified: String? = null
    )

    suspend fun weather(location: RoundedLocation): WeatherResult? = withContext(io) {
        val row = dao.get(location.key)
        val stored = row?.let { decode(it.json) }
        val now = time.now()
        if (row != null && stored != null && now < stored.expiresAt) {
            Timber.d("weather from cache")
            return@withContext result(stored, row.fetchedAt, stale = false)
        }
        when (val fetched = client.fetch(location, stored?.lastModified)) {
            is FetchResult.Fresh -> fresh(location, fetched, now)
                ?: stale(row, stored, "unreadable body")
            is FetchResult.NotModified -> stored?.let {
                save(location, it.copy(expiresAt = expiry(fetched.expiresAt, now)), now)
                result(it, now, stale = false)
            }
            is FetchResult.Failed -> stale(row, stored, fetched.reason)
        }
    }

    /**
     * The stored report without a request (#154: the widgets render from the cache; the weather
     * worker fetches). [WeatherResult.stale] is true once the stored `Expires` has passed.
     */
    suspend fun cached(location: RoundedLocation): WeatherResult? = withContext(io) {
        val row = dao.get(location.key) ?: return@withContext null
        val stored = decode(row.json) ?: return@withContext null
        result(stored, row.fetchedAt, stale = time.now() >= stored.expiresAt)
    }

    /** Daily maintenance (DATABASE_DESIGN §3.5): drops snapshots fetched more than 7 days ago. */
    suspend fun purgeOld(): Int {
        val purged = dao.purgeOlderThan(time.now() - MAX_AGE_MILLIS)
        Timber.d("weather snapshots purged: %d", purged)
        return purged
    }

    private suspend fun fresh(
        location: RoundedLocation,
        f: FetchResult.Fresh,
        now: Long
    ): WeatherResult? {
        val stored = Stored(f.body, expiry(f.expiresAt, now), f.lastModified)
        val report = MetNoParser.parse(f.body, zone(), Instant.ofEpochMilli(now)) ?: return null
        save(location, stored, now)
        Timber.i("weather fetched: %d days", report.days.size)
        return WeatherResult(report, now, stale = false)
    }

    private fun stale(
        row: WeatherSnapshotEntity?,
        stored: Stored?,
        reason: String
    ): WeatherResult? {
        Timber.w(
            "weather not refreshed (%s): %s",
            reason,
            if (stored !=
                null
            ) {
                "stale shown"
            } else {
                "none"
            }
        )
        return if (row != null &&
            stored != null
        ) {
            result(stored, row.fetchedAt, stale = true)
        } else {
            null
        }
    }

    private fun result(stored: Stored, fetchedAt: Long, stale: Boolean): WeatherResult? =
        MetNoParser.parse(stored.body, zone(), Instant.ofEpochMilli(time.now()))
            ?.let { WeatherResult(it, fetchedAt, stale) }

    private suspend fun save(location: RoundedLocation, stored: Stored, now: Long) = dao.upsert(
        WeatherSnapshotEntity(
            locationKey = location.key,
            json = JSON.encodeToString(Stored.serializer(), stored),
            fetchedAt = now,
            ttlSeconds = (stored.expiresAt - now) / MILLIS_PER_SECOND
        )
    )

    private fun expiry(expiresAt: Long?, now: Long): Long =
        maxOf(expiresAt ?: (now + DEFAULT_REFRESH_MILLIS), now + MIN_REFRESH_MILLIS)

    private fun decode(json: String): Stored? =
        runCatching { JSON.decodeFromString(Stored.serializer(), json) }.getOrNull()

    companion object {
        /** MET: identical requests no more often than every 30 minutes (Nordic region). */
        const val MIN_REFRESH_MILLIS = 30L * 60 * 1000

        /** Without an `Expires`: MET updates outside the Nordics every 6 h; ask every 3 h. */
        const val DEFAULT_REFRESH_MILLIS = 3L * 60 * 60 * 1000

        const val MAX_AGE_MILLIS = 7L * 24 * 60 * 60 * 1000
        private const val MILLIS_PER_SECOND = 1000
        private val JSON = Json { ignoreUnknownKeys = true }
    }
}
