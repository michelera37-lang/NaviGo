package it.example.navigator.ui.map

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

fun formatDistance(meters: Double): String =
    if (meters < 1000.0) "${meters.roundToInt()} m"
    else String.format(Locale.ITALY, "%.1f km", meters / 1000.0)

fun formatDuration(seconds: Double): String {
    val totalMinutes = (seconds / 60.0).roundToInt().coerceAtLeast(1)
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours == 0 -> "$minutes min"
        minutes == 0 -> "$hours h"
        else -> "$hours h $minutes min"
    }
}

private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

fun arrivalTime(durationSeconds: Double, now: LocalTime = LocalTime.now()): String =
    now.plusSeconds(durationSeconds.toLong()).format(timeFormatter)
