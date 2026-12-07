package it.example.navigator.navigation

import it.example.navigator.data.routing.RoutePoint
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sqrt

/** Geometria di un percorso: distanze cumulate e proiezione di una posizione sulla linea. */
class RouteGeometry(val points: List<RoutePoint>) {

    val segmentCount: Int = (points.size - 1).coerceAtLeast(0)

    /** cumulative[i] = metri dall'inizio del percorso al punto i. */
    val cumulative: DoubleArray = DoubleArray(points.size)

    init {
        for (i in 1 until points.size) {
            cumulative[i] = cumulative[i - 1] + GeoMath.distance(points[i - 1], points[i])
        }
    }

    val totalMeters: Double
        get() = if (points.isEmpty()) 0.0 else cumulative[points.size - 1]

    data class Projection(
        val segmentIndex: Int,
        /** Metri percorsi lungo la linea fino al punto proiettato. */
        val alongMeters: Double,
        /** Distanza in metri tra la posizione e la linea. */
        val crossTrackMeters: Double,
    )

    /** Proietta la posizione sul segmento più vicino tra [fromSegment] e [toSegmentExclusive]. */
    fun project(
        lat: Double,
        lon: Double,
        fromSegment: Int = 0,
        toSegmentExclusive: Int = segmentCount,
    ): Projection {
        require(segmentCount > 0) { "Percorso senza segmenti" }
        var best: Projection? = null
        for (i in fromSegment until toSegmentExclusive) {
            val a = points[i]
            val b = points[i + 1]
            val mPerLon = GeoMath.metersPerDegree * cos(Math.toRadians(a.lat))
            val bx = (b.lon - a.lon) * mPerLon
            val by = (b.lat - a.lat) * GeoMath.metersPerDegree
            val px = (lon - a.lon) * mPerLon
            val py = (lat - a.lat) * GeoMath.metersPerDegree
            val len2 = bx * bx + by * by
            val t = if (len2 == 0.0) 0.0 else ((px * bx + py * by) / len2).coerceIn(0.0, 1.0)
            val cross = hypot(px - t * bx, py - t * by)
            val segmentLength = cumulative[i + 1] - cumulative[i]
            val candidate = Projection(i, cumulative[i] + t * segmentLength, cross)
            if (best == null || cross < best.crossTrackMeters) best = candidate
        }
        return best ?: throw IllegalArgumentException("Intervallo di segmenti vuoto")
    }
}
