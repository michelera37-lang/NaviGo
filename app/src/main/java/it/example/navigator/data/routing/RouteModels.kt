package it.example.navigator.data.routing

enum class TravelMode(val costing: String) {
    CAR("auto"),
    WALK("pedestrian"),
    BIKE("bicycle"),
}

data class RoutePoint(val lat: Double, val lon: Double)

data class Maneuver(
    val instruction: String,
    val distanceMeters: Double,
    val durationSeconds: Double,
    /** Indice nella forma del percorso dove inizia la manovra; -1 se sconosciuto. */
    val beginShapeIndex: Int = -1,
)

data class Route(
    val distanceMeters: Double,
    val durationSeconds: Double,
    val shape: List<RoutePoint>,
    val maneuvers: List<Maneuver>,
)
