package com.widgets.widgetsapp.core.data.repo

import com.widgets.widgetsapp.core.data.db.FabricDatabase
import com.widgets.widgetsapp.core.data.db.WeatherSnapshotEntity
import com.widgets.widgetsapp.core.data.db.inMemoryDb
import com.widgets.widgetsapp.core.network.weather.HttpResult
import com.widgets.widgetsapp.core.network.weather.MetNoClient
import com.widgets.widgetsapp.core.network.weather.RoundedLocation
import java.io.IOException
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** #150: MET's cache rules, stale-on-error, the rounded key and the 7-day purge. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WeatherRepositoryTest {
    private val db: FabricDatabase = inMemoryDb()
    private var now = 1_000_000L
    private val sent = mutableListOf<Map<String, String>>()
    private var next: () -> HttpResult = { ok() }
    private val client =
        MetNoClient({ _, headers ->
            sent += headers
            next()
        }, "weather@example.com")
    private val repo = WeatherRepository(
        db.weatherDao(),
        client,
        { now },
        { ZoneOffset.UTC },
        Dispatchers.Unconfined
    )
    private val place = RoundedLocation.of(18.9389, 72.8258)

    @After
    fun close() = db.close()

    private fun ok(expires: String? = null) = HttpResult(
        200,
        buildMap {
            put("last-modified", "Tue, 17 Mar 2026 17:30:00 GMT")
            expires?.let { put("expires", it) }
        },
        BODY
    )

    @Test
    fun aFetchIsCachedUntilItExpires() = runBlocking {
        val first = checkNotNull(repo.weather(place))
        assertFalse(first.stale)
        assertEquals(21.5, first.report.temperatureC, 0.0)
        assertEquals("18.9,72.8", db.weatherDao().get("18.9,72.8")?.locationKey)
        now += WeatherRepository.DEFAULT_REFRESH_MILLIS - 1
        repo.weather(place)
        assertEquals(1, sent.size) // no Expires: cached for 3 h
        now += 1
        next = { HttpResult(304, emptyMap(), "") }
        val again = checkNotNull(repo.weather(place))
        assertEquals(2, sent.size)
        assertEquals("Tue, 17 Mar 2026 17:30:00 GMT", sent.last()["If-Modified-Since"])
        assertEquals(now, again.fetchedAt)
        assertFalse(again.stale)
    }

    @Test
    fun anEarlyExpiresStillWaitsThirtyMinutes() = runBlocking {
        next = { ok(expires = "Thu, 01 Jan 1970 00:00:00 GMT") }
        repo.weather(place)
        now += WeatherRepository.MIN_REFRESH_MILLIS - 1
        repo.weather(place)
        assertEquals(1, sent.size)
    }

    @Test
    fun aFailureServesStoredDataAsStale() = runBlocking {
        repo.weather(place)
        now += WeatherRepository.DEFAULT_REFRESH_MILLIS
        next = { throw IOException("offline") }
        val stale = checkNotNull(repo.weather(place))
        assertTrue(stale.stale)
        assertEquals(1_000_000L, stale.fetchedAt)
        next = { HttpResult(200, emptyMap(), "not json") }
        assertTrue(checkNotNull(repo.weather(place)).stale)
    }

    @Test
    fun nothingStoredAndNoDataGivesNull() = runBlocking {
        next = { HttpResult(503, emptyMap(), "") }
        assertNull(repo.weather(place))
        next = { HttpResult(304, emptyMap(), "") }
        assertNull(repo.weather(place))
        db.weatherDao().upsert(WeatherSnapshotEntity("18.9,72.8", "broken", now, 60))
        next = { HttpResult(503, emptyMap(), "") }
        assertNull(repo.weather(place))
    }

    @Test
    fun theCacheIsReadWithoutARequest() = runBlocking {
        assertTrue(repo.enabled)
        assertNull(repo.cached(place))
        repo.weather(place)
        val fresh = checkNotNull(repo.cached(place))
        assertFalse(fresh.stale)
        assertEquals(21.5, fresh.report.temperatureC, 0.0)
        now += WeatherRepository.DEFAULT_REFRESH_MILLIS
        assertTrue(checkNotNull(repo.cached(place)).stale) // past Expires
        assertEquals(1, sent.size) // cached() never fetches
        db.weatherDao().upsert(WeatherSnapshotEntity("18.9,72.8", "broken", now, 60))
        assertNull(repo.cached(place))
    }

    @Test
    fun purgeDropsSnapshotsOlderThanSevenDays() = runBlocking {
        repo.weather(place)
        db.weatherDao().upsert(WeatherSnapshotEntity("0.0,0.0", "{}", now - 1, 60))
        now += WeatherRepository.MAX_AGE_MILLIS
        assertEquals(1, repo.purgeOld())
        assertNotNull(db.weatherDao().get("18.9,72.8"))
        assertNull(db.weatherDao().get("0.0,0.0"))
    }

    private companion object {
        const val BODY = """{"properties":{"timeseries":[{"time":"2026-03-17T18:00:00Z","data":""" +
            """{"instant":{"details":{"air_temperature":21.5}},""" +
            """"next_1_hours":{"summary":{"symbol_code":"rain"}}}}]}}"""
    }
}
