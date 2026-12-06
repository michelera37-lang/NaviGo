package it.example.navigator.domain

/**
 * Natura di un'informazione sui trasporti. Regola del progetto: un orario
 * programmato non va mai presentato come posizione reale del mezzo.
 */
enum class DataFreshness {
    /** Orario da tabella ufficiale. */
    SCHEDULED,

    /** Dato aggiornato in tempo reale da una fonte autorizzata. */
    REAL_TIME,

    /** Stima calcolata, non letta da una fonte. */
    ESTIMATED,

    /** Nessun dato disponibile. */
    UNAVAILABLE,
}

/**
 * Una partenza da mostrare all'utente. Se il dato non è disponibile non esiste
 * un tempo di attesa: i minuti sono nulli se e solo se [freshness] è
 * [DataFreshness.UNAVAILABLE].
 */
data class Departure(
    val minutesFromNow: Int?,
    val freshness: DataFreshness,
) {
    init {
        require((minutesFromNow == null) == (freshness == DataFreshness.UNAVAILABLE)) {
            "minutesFromNow deve essere nullo solo con freshness UNAVAILABLE"
        }
        require(minutesFromNow == null || minutesFromNow >= 0) {
            "minutesFromNow non può essere negativo"
        }
    }
}
