package it.example.navigator.data.geocoding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NominatimParserTest {

    // Dati di prova che imitano la struttura jsonv2 di Nominatim. Non sono dati dell'app.
    private val fixture = """
        [
          {"lat":"45.6905","lon":"9.6700","name":"Stazione di Prova","display_name":"Stazione di Prova, Via Esempio, Città Test, Italia"},
          {"lat":"45.7000","lon":"9.6800","name":"","display_name":"Via Senza Nome, Città Test, Italia"},
          {"lat":"abc","lon":"9.6800","name":"Coordinate rotte","display_name":"Coordinate rotte"},
          {"lat":"95.0","lon":"9.6800","name":"Fuori scala","display_name":"Fuori scala"}
        ]
    """.trimIndent()

    @Test
    fun parsesValidResultsAndSkipsInvalidOnes() {
        val results = NominatimParser.parse(fixture)
        assertEquals(2, results.size)
        assertEquals("Stazione di Prova", results[0].name)
        assertEquals(45.6905, results[0].latitude, 0.0)
        assertEquals(9.6700, results[0].longitude, 0.0)
    }

    @Test
    fun usesFirstPartOfDisplayNameWhenNameIsEmpty() {
        val results = NominatimParser.parse(fixture)
        assertEquals("Via Senza Nome", results[1].name)
    }

    @Test
    fun emptyArrayGivesNoResults() {
        assertTrue(NominatimParser.parse("[]").isEmpty())
    }

    @Test(expected = org.json.JSONException::class)
    fun nonJsonBodyIsRejected() {
        NominatimParser.parse("<html>errore</html>")
    }
}
