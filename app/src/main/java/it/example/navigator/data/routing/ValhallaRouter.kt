package it.example.navigator.data.routing

import it.example.navigator.AppConfig
import it.example.navigator.data.geocoding.RateLimitedException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Percorsi tramite il Valhalla pubblico di FOSSGIS.
 *
 * ATTENZIONE: server dimostrativo, max 1 richiesta al secondo, nessuna garanzia di disponibilità,
 * non destinato alla produzione. Per distribuire l'app serve un Valhalla autogestito.
 * Le stime NON includono traffico in tempo reale.
 */
class ValhallaRouter(
    private val userAgent: String,
    private val baseUrl: String = AppConfig.ROUTING_BASE_URL,
) : RoutingProvider {

    private val mutex = Mutex()
    private var lastRequestAtMs = 0L

    override suspend fun route(from: RoutePoint, to: RoutePoint, mode: TravelMode): List<Route> =
        mutex.withLock {
            val wait = MIN_INTERVAL_MS - (nowMs() - lastRequestAtMs)
            if (wait > 0) delay(wait)
            lastRequestAtMs = nowMs()
            val response = withContext(Dispatchers.IO) {
                post("$baseUrl/route", buildRequest(from, to, mode))
            }
            val routes = ValhallaParser.parse(response)
            if (routes.isEmpty()) throw NoRouteException()
            routes
        }

    private fun buildRequest(from: RoutePoint, to: RoutePoint, mode: TravelMode): String =
        JSONObject()
            .put(
                "locations",
                JSONArray()
                    .put(JSONObject().put("lat", from.lat).put("lon", from.lon))
                    .put(JSONObject().put("lat", to.lat).put("lon", to.lon))
            )
            .put("costing", mode.costing)
            .put("units", "km")
            .put("language", "it-IT")
            .put("alternates", ALTERNATES)
            .toString()

    private fun post(url: String, body: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("User-Agent", userAgent)
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Accept", "application/json")
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code == 429 || code == 403) throw RateLimitedException()
            if (code == 400) throw NoRouteException()
            if (code !in 200..299) throw IOException("HTTP $code")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun nowMs(): Long = System.nanoTime() / 1_000_000

    private companion object {
        const val MIN_INTERVAL_MS = 1100L
        const val ALTERNATES = 2
        const val TIMEOUT_MS = 20_000
    }
}
