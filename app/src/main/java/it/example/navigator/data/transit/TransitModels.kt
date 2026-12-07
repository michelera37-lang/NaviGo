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
