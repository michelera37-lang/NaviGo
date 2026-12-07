package it.example.navigator.navigation

import it.example.navigator.data.routing.Route
import it.example.navigator.data.routing.TravelMode
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Risultato dell'elaborazione di una posizione GPS. */
data class NavUpdate(
    /** Istruzione della prossima manovra. */
    val upcomingInstruction: String?,
    val distanceToUpcomingMeters: Double?,
    val remainingMeters: Double,
    /** Stima proporzionale alla distanza residua, senza traffico. */
    val remainingSeconds: Double,
    val offRoute: Boolean,
    val arrived: Boolean,
    /** Frasi da pronunciare ora (di norma zero o una). */
    val announcements: List<String>,
)

/**
 * Segue la posizione lungo un percorso già calcolato: avanzamento, prossima manovra,
 * annunci vocali, fuori percorso, arrivo. Logica pura, senza dipendenze Android.
 */
class NavigationEngine(
    private val route: Route,
    private val mode: TravelMode,
    announceStart: Boolean = true,
) {
    private val geometry = RouteGeometry(route.shape)
    private val thresholds = thresholdsFor(mode)
    private val maneuverStarts: DoubleArray = computeManeuverStarts()

    private var lastSegment = 0
    private var offRouteFixes = 0
    private var startPending = announceStart
    private var arrivalAnnounced = false
    private val announced = HashSet<Int>()

    init {
        require(geometry.segmentCount > 0) { "Il percorso deve avere almeno due punti" }
    }

    fun onLocation(lat: Double, lon: Double, accuracyMeters: Float?): NavUpdate {
        val segments = geometry.segmentCount
        var projection = geometry.project(
            lat, lon,
            fromSegment = max(0, lastSegment - 3),
            toSegmentExclusive = min(segments, lastSegment + SEARCH_WINDOW),
        )
        val threshold = max(thresholds.offRouteMeters, (accuracyMeters ?: 0f) * 2.0)
        if (projection.crossTrackMeters > threshold) {
            projection = geometry.project(lat, lon) // ricerca su tutto il percorso
        }
        lastSegment = projection.segmentIndex

        val isOff = projection.crossTrackMeters > threshold
        offRouteFixes = if (isOff) offRouteFixes + 1 else 0

        val along = projection.alongMeters
        val total = geometry.totalMeters
        val remaining = (total - along).coerceAtLeast(0.0)
        val remainingSeconds = if (total > 0.0) route.durationSeconds * remaining / total else 0.0
        val arrived = !isOff && remaining <= thresholds.arrivalMeters

        val maneuvers = route.maneuvers
        var upcomingInstruction: String? = null
        var distanceToUpcoming: Double? = null
        var upcomingIndex = -1
        if (maneuvers.isNotEmpty()) {
            var current = 0
            for (i in maneuvers.indices) {
                if (maneuverStarts[i] <= along + START_TOLERANCE_M) current = i
            }
            upcomingIndex = min(current + 1, maneuvers.lastIndex)
            upcomingInstruction = maneuvers[upcomingIndex].instruction
            distanceToUpcoming = (maneuverStarts[upcomingIndex] - along).coerceAtLeast(0.0)
        }

        val speech = ArrayList<String>()
        if (startPending) {
            startPending = false
            if (!isOff && maneuvers.isNotEmpty()) speech += maneuvers[0].instruction
        }
        if (!isOff && !arrived && upcomingIndex in 0 until maneuvers.lastIndex) {
            val d = distanceToUpcoming ?: Double.MAX_VALUE
            val instruction = maneuvers[upcomingIndex].instruction
            val farKey = upcomingIndex * 2
            val nearKey = farKey + 1
            if (d <= thresholds.nearMeters && nearKey !in announced) {
                announced += farKey
                announced += nearKey
                speech += instruction
            } else if (d > thresholds.nearMeters && d <= thresholds.farMeters && farKey !in announced) {
                announced += farKey
                speech += "Tra ${spokenDistance(d)}, ${instruction.replaceFirstChar { it.lowercase() }}"
            }
        }
        if (arrived && !arrivalAnnounced) {
            arrivalAnnounced = true
            speech += ARRIVAL_PHRASE
        }

        return NavUpdate(
            upcomingInstruction = upcomingInstruction,
            distanceToUpcomingMeters = distanceToUpcoming,
            remainingMeters = remaining,
            remainingSeconds = remainingSeconds,
            offRoute = offRouteFixes >= OFF_ROUTE_FIXES,
            arrived = arrived,
            announcements = speech,
        )
    }

    private fun spokenDistance(meters: Double): String {
        val step = thresholds.speechStepMeters
        val rounded = ((meters / step).roundToInt() * step).coerceAtLeast(step)
        return "$rounded metri"
    }

    /** Metri lungo il percorso a cui inizia ogni manovra. */
    private fun computeManeuverStarts(): DoubleArray {
        val maneuvers = route.maneuvers
        val shapeIndexesOk = maneuvers.all { it.beginShapeIndex in route.shape.indices }
        val starts = DoubleArray(maneuvers.size)
        var sum = 0.0
        for (i in maneuvers.indices) {
            starts[i] = if (shapeIndexesOk) geometry.cumulative[maneuvers[i].beginShapeIndex] else sum
            sum += maneuvers[i].distanceMeters
        }
        return starts
    }

    private data class Thresholds(
        val farMeters: Double,
        val nearMeters: Double,
        val offRouteMeters: Double,
        val arrivalMeters: Double,
        val speechStepMeters: Int,
    )

    private companion object {
        const val SEARCH_WINDOW = 200
        const val START_TOLERANCE_M = 1.0
        const val OFF_ROUTE_FIXES = 3
        const val ARRIVAL_PHRASE = "Sei arrivato a destinazione."

        fun thresholdsFor(mode: TravelMode) = when (mode) {
            TravelMode.CAR -> Thresholds(300.0, 60.0, 40.0, 25.0, 50)
            TravelMode.BIKE -> Thresholds(120.0, 30.0, 30.0, 15.0, 10)
            TravelMode.WALK -> Thresholds(60.0, 20.0, 25.0, 12.0, 10)
        }
    }
}
