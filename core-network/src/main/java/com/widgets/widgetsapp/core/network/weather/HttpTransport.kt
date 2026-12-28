package com.widgets.widgetsapp.core.network.weather

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** One HTTP GET result; header names are lower case. */
data class HttpResult(val code: Int, val headers: Map<String, String>, val body: String)

/** A plain GET, so tests can stand in for the network. Throws [IOException] on network errors. */
fun interface HttpTransport {
    fun get(url: String, headers: Map<String, String>): HttpResult
}

/** [HttpTransport] on the platform's `HttpURLConnection` (no extra library, #150). */
class UrlConnectionTransport(private val timeoutMillis: Int = TIMEOUT_MILLIS) : HttpTransport {
    override fun get(url: String, headers: Map<String, String>): HttpResult {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = timeoutMillis
            connection.readTimeout = timeoutMillis
            connection.instanceFollowRedirects = false
            headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
            val code = connection.responseCode
            val stream = if (code >= HttpURLConnection.HTTP_BAD_REQUEST) {
                connection.errorStream
            } else {
                connection.inputStream
            }
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val received = connection.headerFields
                .filterKeys { it != null }
                .mapKeys { it.key.lowercase() }
                .mapValues { it.value.firstOrNull().orEmpty() }
            HttpResult(code, received, body)
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val TIMEOUT_MILLIS = 15_000
    }
}
