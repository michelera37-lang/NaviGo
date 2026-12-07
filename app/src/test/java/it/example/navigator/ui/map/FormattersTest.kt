package it.example.navigator.ui.map

import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {
    @Test fun metersBelowOneKilometer() = assertEquals("850 m", formatDistance(850.0))
    @Test fun kilometersUseItalianComma() = assertEquals("3,4 km", formatDistance(3400.0))
    @Test fun shortDurationIsAtLeastOneMinute() = assertEquals("1 min", formatDuration(20.0))
    @Test fun minutesOnly() = assertEquals("5 min", formatDuration(300.0))
    @Test fun hoursAndMinutes() = assertEquals("1 h 5 min", formatDuration(3900.0))
    @Test fun exactHours() = assertEquals("1 h", formatDuration(3600.0))
    @Test fun arrivalAddsDuration() =
        assertEquals("14:05", arrivalTime(300.0, LocalTime.of(14, 0)))
}
