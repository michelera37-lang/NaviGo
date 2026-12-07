package it.example.navigator.data.routing

import kotlin.math.pow

object Polyline {
    /** Decodifica una polilinea codificata (Valhalla usa precisione 6, Google usa 5). */
    fun decode(encoded: String, precision: Int = 6): List<RoutePoint> {
        val factor = 10.0.pow(precision)
        val points = ArrayList<RoutePoint>()
        var index = 0
        var lat = 0
        var lon = 0
        while (index < encoded.length) {
            val (dLat, afterLat) = readValue(encoded, index)
            val (dLon, afterLon) = readValue(encoded, afterLat)
            index = afterLon
            lat += dLat
            lon += dLon
            points += RoutePoint(lat / factor, lon / factor)
        }
        return points
    }

    private fun readValue(encoded: String, start: Int): Pair<Int, Int> {
        var index = start
        var result = 0
        var shift = 0
        var byte: Int
        do {
            val ch = encoded.getOrNull(index++)
                ?: throw IllegalArgumentException("Polilinea non valida")
            byte = ch.code - 63
            result = result or ((byte and 0x1f) shl shift)
            shift += 5
        } while (byte >= 0x20)
        val delta = if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)
        return delta to index
    }
}
