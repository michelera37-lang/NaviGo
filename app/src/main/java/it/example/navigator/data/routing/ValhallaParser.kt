package it.example.navigator.data.routing

import org.json.JSONObject

object ValhallaParser {
    /** Legge la risposta di /route: percorso principale ("trip") e alternative ("alternates"). */
    fun parse(json: String): List<Route> {
        val root = JSONObject(json)
        val routes = ArrayList<Route>()
        root.optJSONObject("trip")?.let { routes += toRoute(it) }
        root.optJSONArray("alternates")?.let { alternates ->
            for (i in 0 until alternates.length()) {
                alternates.optJSONObject(i)?.optJSONObject("trip")?.let { routes += toRoute(it) }
            }
        }
        return routes
    }

    private fun toRoute(trip: JSONObject): Route {
        val leg = trip.getJSONArray("legs").getJSONObject(0)
        val summary = trip.getJSONObject("summary")
        val maneuvers = ArrayList<Maneuver>()
        val raw = leg.optJSONArray("maneuvers")
        if (raw != null) {
            for (i in 0 until raw.length()) {
                val m = raw.optJSONObject(i) ?: continue
                val instruction = m.optString("instruction").trim()
                if (instruction.isEmpty()) continue
                maneuvers += Maneuver(
                    instruction = instruction,
                    distanceMeters = m.optDouble("length", 0.0) * 1000.0, // Valhalla: km
                    durationSeconds = m.optDouble("time", 0.0),
                    beginShapeIndex = m.optInt("begin_shape_index", -1),
                )
            }
        }
        return Route(
            distanceMeters = summary.getDouble("length") * 1000.0,
            durationSeconds = summary.getDouble("time"),
            shape = Polyline.decode(leg.getString("shape"), precision = 6),
            maneuvers = maneuvers,
        )
    }
}
