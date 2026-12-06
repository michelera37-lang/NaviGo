package it.example.navigator.data.geocoding

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Collections
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Ricerca tramite il Nominatim pubblico di OpenStreetMap.
 *
 * ATTENZIONE: la policy del server pubblico consente al massimo 1 richiesta al secondo per l'INTERA
 * app (somma di tutti gli utenti), vieta l'autocompletamento a ogni tasto e richiede un User-Agent
 * identificativo. Va bene per prove personali; per distribuire l'app serve un Nominatim autogestito.
 * Qui: ricerca solo su richiesta esplicita, intervallo minimo tra le chiamate e cache in memoria.
 */
class NominatimGeocoder(
    private val userAgent: String,
    private val baseUrl: String = "https://nominatim.openstreetmap.org",
) : GeocodingProvider {

    private val mutex = Mutex()
    private var lastRequestAtMs = 0L

    private val cache: MutableMap<String, List<PlaceResult>> = Collections.synchronizedMap(
        object : LinkedHashMap<String, List<PlaceResult>>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<PlaceResult>>): Boolean =
                size > MAX_CACHE_ENTRIES
        }
    )

    override suspend fun search(query: String): List<PlaceResult> {
        val key = query.trim().lowercase()
        cache[key]?.let { return it }
        return mutex.withLock {
            cache[key]?.let { return@withLock it }
            val wait = MIN_INTERVAL_MS - (nowMs() - lastRequestAtMs)
            if (wait > 0) delay(wait)
            lastRequestAtMs = nowMs()
            val url = "$baseUrl/search?q=${URLEncoder.encode(key, "UTF-8")}" +
                "&format=jsonv2&limit=$LIMIT&accept-language=it"
            val body = withContext(Dispatchers.IO) { httpGet(url) }
            NominatimParser.parse(body).also { cache[key] = it }
        }
    }

    private fun httpGet(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.setRequestProperty("User-Agent", userAgent)
            conn.setRequestProperty("Accept", "application/json")
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            val code = conn.responseCode
            if (code == 403 || code == 429) throw RateLimitedException()
            if (code !in 200..299) throw IOException("HTTP $code")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun nowMs(): Long = System.nanoTime() / 1_000_000

    private companion object {
        const val MIN_INTERVAL_MS = 1100L
        const val LIMIT = 8
        const val TIMEOUT_MS = 10_000
        const val MAX_CACHE_ENTRIES = 30
    }
}
