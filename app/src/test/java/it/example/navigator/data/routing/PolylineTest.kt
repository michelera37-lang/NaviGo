package it.example.navigator.data.routing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PolylineTest {

    @Test
    fun decodesGoogleReferenceExampleWithPrecision5() {
        // Esempio di riferimento della documentazione degli algoritmi di polilinea di Google.
        val points = Polyline.decode("_p~iF~ps|U_ulLnnqC_mqNvxq`@", precision = 5)
        assertEquals(3, points.size)
        assertEquals(38.5, points[0].lat, 1e-9)
        assertEquals(-120.2, points[0].lon, 1e-9)
        assertEquals(40.7, points[1].lat, 1e-9)
        assertEquals(-120.95, points[1].lon, 1e-9)
        assertEquals(43.252, points[2].lat, 1e-9)
        assertEquals(-126.453, points[2].lon, 1e-9)
    }

    @Test
    fun decodesPrecision6Shape() {
        val points = Polyline.decode("_hucvA_vemQowHowHowHowH", precision = 6)
        assertEquals(3, points.size)
        assertEquals(45.6900, points[0].lat, 1e-9)
        assertEquals(9.6800, points[2].lon, 1e-9)
    }

    @Test
    fun emptyStringGivesNoPoints() {
        assertTrue(Polyline.decode("").isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun truncatedInputIsRejected() {
        Polyline.decode("_p~iF~ps|U_", precision = 5)
    }
}
