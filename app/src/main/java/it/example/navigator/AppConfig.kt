package it.example.navigator

object AppConfig {
    /** Stile mappa OpenFreeMap (vettoriale, senza chiave API). Attribuzione richiesta: la mostra MapLibre. */
    const val MAP_STYLE_URL = "https://tiles.openfreemap.org/styles/dark"

    /** Vista iniziale: Bergamo. */
    const val START_LAT = 45.6983
    const val START_LON = 9.6773
    const val START_ZOOM = 12.0

    /** Server di routing Valhalla pubblico (FOSSGIS): max 1 richiesta/s, nessuna garanzia, solo prove. */
    const val ROUTING_BASE_URL = "https://valhalla1.openstreetmap.de"

    /** User-Agent che identifica l'app, richiesto dalla policy del Nominatim pubblico. */
    const val USER_AGENT =
        "Navigator/0.3 (Android; build di prova; https://github.com/michelera37-lang/NaviGo)"
}
