package it.example.navigator.data.transit

import java.time.LocalDate
import java.time.LocalTime

enum class TransitOperator(val displayName: String, val downloadUrl: String) {
    ATB("ATB", "https://www.cciss.it/nap/mmtis/public/api/v1/download/blob/Asset/131309/checkedResource"),
    TEB("TEB", "https://www.cciss.it/nap/mmtis/public/api/v1/download/blob/Asset/663958/checkedResource"),
}

data class TransitStop(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val operator: TransitOperator,
    val privateCode: String = "",
)

data class TransitLine(
    val id: String,
    val publicCode: String,
    val name: String,
    val mode: String,
    val operator: TransitOperator,
)

data class TransitDeparture(
    val journeyId: String,
    val line: TransitLine,
    val direction: String,
    val departure: LocalTime?,
    val arrival: LocalTime?,
    val stopSequence: Int,
)

data class TransitStopDetails(
    val stop: TransitStop,
    val lines: List<TransitLine>,
    val departures: List<TransitDeparture>,
    val serviceDate: LocalDate,
)

internal fun parseNetexCoordinatePair(value: String): Pair<Double, Double>? {
    val parts = value.trim().split(Regex("\\s+"))
    if (parts.size < 2) return null
    val latitude = parts[0].toDoubleOrNull() ?: return null
    val longitude = parts[1].toDoubleOrNull() ?: return null
    if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
    return latitude to longitude
}
