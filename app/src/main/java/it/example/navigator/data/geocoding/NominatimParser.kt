package it.example.navigator.data.geocoding

import org.json.JSONArray

object NominatimParser {
    /** Legge la risposta `format=jsonv2` di Nominatim. Scarta i risultati senza coordinate valide. */
    fun parse(json: String): List<PlaceResult> {
        val array = JSONArray(json)
        val out = ArrayList<PlaceResult>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val lat = obj.optString("lat").toDoubleOrNull() ?: continue
            val lon = obj.optString("lon").toDoubleOrNull() ?: continue
            if (lat !in -90.0..90.0 || lon !in -180.0..180.0) continue
            val display = obj.optString("display_name").trim()
            val name = obj.optString("name").trim().ifEmpty { display.substringBefore(',').trim() }
            if (name.isEmpty()) continue
            out += PlaceResult(
                name = name,
                displayName = display.ifEmpty { name },
                latitude = lat,
                longitude = lon,
            )
        }
        return out
    }
}
