package it.example.navigator.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DepartureTest {

    @Test
    fun scheduledDepartureKeepsMinutesAndLabel() {
        val d = Departure(minutesFromNow = 4, freshness = DataFreshness.SCHEDULED)
        assertEquals(4, d.minutesFromNow)
        assertEquals(DataFreshness.SCHEDULED, d.freshness)
    }

    @Test
    fun unavailableDepartureHasNoMinutes() {
        val d = Departure(minutesFromNow = null, freshness = DataFreshness.UNAVAILABLE)
        assertEquals(null, d.minutesFromNow)
    }

    @Test
    fun unavailableWithMinutesIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            Departure(minutesFromNow = 3, freshness = DataFreshness.UNAVAILABLE)
        }
    }

    @Test
    fun availableWithoutMinutesIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            Departure(minutesFromNow = null, freshness = DataFreshness.REAL_TIME)
        }
    }

    @Test
    fun negativeMinutesAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            Departure(minutesFromNow = -1, freshness = DataFreshness.ESTIMATED)
        }
    }
}
