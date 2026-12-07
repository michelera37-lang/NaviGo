package it.example.navigator.data.routing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ValhallaParserTest {

    // Risposta di prova con la struttura di Valhalla /route. Non sono dati reali dell'app.
    private val fixture = """
        {
          "trip": {
            "legs": [{
              "shape": "_hucvA_vemQowHowHowHowH",
              "maneuvers": [
                {"instruction": "Dirigiti a nord su Via di Prova.", "length": 0.35, "time": 60.0, "begin_shape_index": 0},
                {"instruction": "", "length": 0.1, "time": 10.0},
                {"instruction": "Sei arrivato a destinazione.", "length": 0.0, "time": 0.0}
              ]
            }],
            "summary": {"length": 1.25, "time": 300.0}
          },
          "alternates": [{
            "trip": {
              "legs": [{"shape": "_hucvA_vemQ_pR_pR", "maneuvers": []}],
              "summary": {"length": 1.5, "time": 420.0}
            }
          }]
        }
    """.trimIndent()

    @Test
    fun parsesMainRouteAndAlternates() {
        val routes = ValhallaParser.parse(fixture)
        assertEquals(2, routes.size)
        assertEquals(1250.0, routes[0].distanceMeters, 1e-6)
        assertEquals(300.0, routes[0].durationSeconds, 1e-6)
        assertEquals(3, routes[0].shape.size)
        assertEquals(1500.0, routes[1].distanceMeters, 1e-6)
        assertEquals(2, routes[1].shape.size)
    }

    @Test
    fun skipsManeuversWithoutInstruction() {
        val maneuvers = ValhallaParser.parse(fixture)[0].maneuvers
        assertEquals(2, maneuvers.size)
        assertEquals("Dirigiti a nord su Via di Prova.", maneuvers[0].instruction)
        assertEquals(350.0, maneuvers[0].distanceMeters, 1e-6)
    }

    @Test
    fun readsBeginShapeIndexWhenPresent() {
        val maneuvers = ValhallaParser.parse(fixture)[0].maneuvers
        assertEquals(0, maneuvers[0].beginShapeIndex)
        assertEquals(-1, maneuvers[1].beginShapeIndex)
    }

    @Test
    fun responseWithoutTripGivesNoRoutes() {
        assertTrue(ValhallaParser.parse("{}").isEmpty())
    }

    @Test(expected = org.json.JSONException::class)
    fun nonJsonBodyIsRejected() {
        ValhallaParser.parse("<html>errore</html>")
    }
}
