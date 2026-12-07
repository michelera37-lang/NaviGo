package it.example.navigator.data.transit

enum class TransitOperator(val displayName: String, val downloadUrl: String) {
    ATB(
        displayName = "ATB",
        downloadUrl = "https://www.cciss.it/nap/mmtis/public/api/v1/download/blob/Asset/131309/checkedResource",
    ),
    TEB(
        displayName = "TEB",
        downloadUrl = "https://www.cciss.it/nap/mmtis/public/api/v1/download/blob/Asset/663958/checkedResource",
    ),
}

data class TransitStop(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val operator: TransitOperator,
)

/**
 * NeTEx GML positions in the Italian snapshots are published as "latitude longitude"
 * (for example: "45.693769 9.671016"). Returns null for malformed/out-of-range values.
 */
internal fun parseNetexCoordinatePair(value: String): Pair<Double, Double>? {
    val parts = value.trim().split(Regex("\\s+"))
    if (parts.size < 2) return null
    val latitude = parts[0].toDoubleOrNull() ?: return null
    val longitude = parts[1].toDoubleOrNull() ?: return null
    if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
    return latitude to longitude
}
