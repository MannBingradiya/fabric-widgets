package com.widgets.widgetsapp.core.network.weather

import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.net.InetSocketAddress
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The client through a stand-in transport, and the real transport against a local JDK server. */
class MetNoClientTest {
    private val place = RoundedLocation.of(18.9389, 72.8258)
    private val sent = mutableListOf<Pair<String, Map<String, String>>>()
    private var server: HttpServer? = null

    @After
    fun stop() {
        server?.stop(0)
    }

    private fun client(result: HttpResult, contact: String = "weather@example.com") =
        MetNoClient({ url, headers ->
            sent += url to headers
            result
        }, contact, "https://x/c")

    @Test
    fun freshDataCarriesExpiresAndLastModified() {
        val r = client(
            HttpResult(
                200,
                mapOf(
                    "expires" to "Tue, 17 Mar 2026 18:30:00 GMT",
                    "last-modified" to "Tue, 17 Mar 2026 17:30:00 GMT"
                ),
                "{}"
            )
        ).fetch(place, lastModified = null)
        r as FetchResult.Fresh
        assertEquals(1_773_772_200_000L, r.expiresAt)
        assertEquals("Tue, 17 Mar 2026 17:30:00 GMT", r.lastModified)
        val (url, headers) = sent.single()
        assertEquals("https://x/c?lat=18.9&lon=72.8", url)
        assertEquals("FabricWidgets/1.0 weather@example.com", headers["User-Agent"])
        assertFalse(headers.containsKey("If-Modified-Since"))
    }

    @Test
    fun notModifiedAndErrors() {
        val nm = client(HttpResult(304, mapOf("expires" to "bad date"), ""))
            .fetch(place, "Tue, 17 Mar 2026 17:30:00 GMT")
        assertEquals(FetchResult.NotModified(null), nm)
        assertEquals("Tue, 17 Mar 2026 17:30:00 GMT", sent.single().second["If-Modified-Since"])
        assertEquals(
            FetchResult.Failed(429, "http"),
            client(HttpResult(429, emptyMap(), "")).fetch(place, null)
        )
        val offline = MetNoClient({ _, _ -> throw IOException("down") }, "c").fetch(place, null)
        assertEquals(FetchResult.Failed(0, "network"), offline)
    }

    @Test
    fun noContactMeansNoRequest() {
        val c = client(HttpResult(200, emptyMap(), "{}"), contact = " ")
        assertFalse(c.enabled)
        assertEquals(FetchResult.Failed(0, "no contact"), c.fetch(place, null))
        assertTrue(sent.isEmpty())
    }

    @Test
    fun parseDateReadsRfc1123() {
        assertEquals(0L, MetNoClient.parseDate("Thu, 01 Jan 1970 00:00:00 GMT"))
        assertNull(MetNoClient.parseDate(null))
        assertNull(MetNoClient.parseDate("tomorrow"))
    }

    @Test
    fun urlConnectionTransportSendsHeadersAndReadsBothStreams() {
        val seen = mutableMapOf<String, String?>()
        val http = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).also { server = it }
        http.createContext("/ok") { ex ->
            seen["agent"] = ex.requestHeaders.getFirst("User-Agent")
            ex.responseHeaders.add("Expires", "Thu, 01 Jan 1970 00:00:00 GMT")
            val bytes = "{\"a\":1}".toByteArray()
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        http.createContext("/err") { ex ->
            val bytes = "nope".toByteArray()
            ex.sendResponseHeaders(422, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        http.start()
        val base = "http://127.0.0.1:${http.address.port}"
        val transport = UrlConnectionTransport(timeoutMillis = 5_000)
        val ok = transport.get("$base/ok", mapOf("User-Agent" to "FabricWidgets/1.0 t"))
        assertEquals(200, ok.code)
        assertEquals("{\"a\":1}", ok.body)
        assertEquals("Thu, 01 Jan 1970 00:00:00 GMT", ok.headers["expires"])
        assertEquals("FabricWidgets/1.0 t", seen["agent"])
        val err = transport.get("$base/err", emptyMap())
        assertEquals(422, err.code)
        assertEquals("nope", err.body)
    }

    @Test
    fun theBuildClientUsesTheBuildContact() {
        // CI and a fresh checkout have no metno.contact, so the build client is off there.
        assertEquals(
            MetNoClient.fromBuild().enabled,
            com.widgets.widgetsapp.core.network.BuildConfig.METNO_CONTACT.isNotBlank()
        )
    }
}
