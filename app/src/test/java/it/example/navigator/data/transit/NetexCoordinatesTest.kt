package it.example.navigator.data.transit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NetexCoordinatesTest {
    @Test
    fun parsesItalianGmlLatitudeLongitudePair() {
        val result = parseNetexCoordinatePair("45.693769 9.671016")
        assertEquals(45.693769, result?.first ?: Double.NaN, 0.000001)
        assertEquals(9.671016, result?.second ?: Double.NaN, 0.000001)
    }

    @Test
    fun parsesWhitespaceAndLineBreaks() {
        val result = parseNetexCoordinatePair("  45.691398\n  9.676672  ")
        assertEquals(45.691398, result?.first ?: Double.NaN, 0.000001)
        assertEquals(9.676672, result?.second ?: Double.NaN, 0.000001)
    }

    @Test
    fun rejectsMalformedOrOutOfRangeCoordinates() {
        assertNull(parseNetexCoordinatePair(""))
        assertNull(parseNetexCoordinatePair("45.6"))
        assertNull(parseNetexCoordinatePair("north east"))
        assertNull(parseNetexCoordinatePair("91 9"))
        assertNull(parseNetexCoordinatePair("45 181"))
    }
}
