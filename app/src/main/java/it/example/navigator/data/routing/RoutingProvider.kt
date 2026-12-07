package it.example.navigator.data.routing

import java.io.IOException

/** Motore di calcolo percorsi: sostituibile (es. con un Valhalla autogestito). */
interface RoutingProvider {
    /** Restituisce il percorso principale seguito dalle eventuali alternative. */
    @Throws(IOException::class)
    suspend fun route(from: RoutePoint, to: RoutePoint, mode: TravelMode): List<Route>
}

/** Il servizio non ha trovato nessun percorso tra i due punti. */
class NoRouteException : Exception("Nessun percorso trovato")
