package it.example.navigator.data.geocoding

import java.io.IOException

/** Fornitore di ricerca luoghi: sostituibile (es. con un Nominatim autogestito). */
interface GeocodingProvider {
    @Throws(IOException::class)
    suspend fun search(query: String): List<PlaceResult>
}

/** Il servizio ha rifiutato la richiesta per troppe chiamate (HTTP 403/429). */
class RateLimitedException : IOException("Troppe richieste al servizio di ricerca")
