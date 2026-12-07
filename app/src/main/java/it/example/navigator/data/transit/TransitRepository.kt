package it.example.navigator.data.transit

import android.content.Context
import android.util.Xml
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser

class TransitRepository(context: Context) {
    private val cacheDir = File(context.applicationContext.cacheDir, "transit-netex").apply { mkdirs() }

    suspend fun getStops(operator: TransitOperator, forceRefresh: Boolean = false): List<TransitStop> =
        withContext(Dispatchers.IO) {
            val archive = File(cacheDir, "${operator.name.lowercase()}.xml.gz")
            val isFresh = archive.isFile && System.currentTimeMillis() - archive.lastModified() < CACHE_TTL_MS
            if (forceRefresh || !isFresh) download(operator, archive)
            parseStops(operator, archive)
        }

    private fun download(operator: TransitOperator, destination: File) {
        val connection = (URL(operator.downloadUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/gzip, application/octet-stream")
        }
        val temporary = File(destination.parentFile, destination.name + ".part")
        try {
            connection.connect()
            check(connection.responseCode in 200..299) {
                "Il catalogo NAP ha risposto con HTTP ${connection.responseCode}"
            }
            val declaredLength = connection.contentLengthLong
            check(declaredLength <= MAX_COMPRESSED_BYTES) { "Archivio NeTEx troppo grande" }
            connection.inputStream.use { input ->
                FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        check(total <= MAX_COMPRESSED_BYTES) { "Archivio NeTEx supera il limite consentito" }
                        output.write(buffer, 0, count)
                    }
                }
            }
            // Verifica il gzip prima di sostituire l'ultima copia valida.
            GZIPInputStream(BufferedInputStream(FileInputStream(temporary))).use { it.read() }
            Files.move(temporary.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (error: Exception) {
            temporary.delete()
            throw error
        } finally {
            connection.disconnect()
        }
    }

    private fun parseStops(operator: TransitOperator, archive: File): List<TransitStop> {
        val input = GZIPInputStream(BufferedInputStream(FileInputStream(archive)))
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            setInput(input, "UTF-8")
        }
        val result = mutableListOf<TransitStop>()
        var stopDepth = -1
        var stopId: String? = null
        var stopName: String? = null
        var latitude: Double? = null
        var longitude: Double? = null

        try {
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name.substringAfter(':')) {
                            "StopPlace" -> {
                                stopDepth = parser.depth
                                stopId = parser.getAttributeValue(null, "id")
                                stopName = null
                                latitude = null
                                longitude = null
                            }
                            "Name" -> if (stopDepth >= 0 && stopName == null) {
                                stopName = parser.nextText().trim().takeIf(String::isNotEmpty)
                            }
                            "Latitude" -> if (stopDepth >= 0 && latitude == null) {
                                latitude = parser.nextText().trim().toDoubleOrNull()
                            }
                            "Longitude" -> if (stopDepth >= 0 && longitude == null) {
                                longitude = parser.nextText().trim().toDoubleOrNull()
                            }
                            "pos" -> if (stopDepth >= 0 && (latitude == null || longitude == null)) {
                                // The official ATB/TEB StopPlace samples encode their centroid
                                // as GML "latitude longitude", not separate Latitude/Longitude tags.
                                val coordinates = parseNetexCoordinatePair(parser.nextText())
                                if (coordinates != null) {
                                    latitude = latitude ?: coordinates.first
                                    longitude = longitude ?: coordinates.second
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> if (
                        parser.name.substringAfter(':') == "StopPlace" && parser.depth == stopDepth
                    ) {
                        val lat = latitude
                        val lon = longitude
                        val id = stopId
                        val name = stopName
                        if (id != null && name != null && lat != null && lon != null &&
                            lat in -90.0..90.0 && lon in -180.0..180.0
                        ) {
                            result += TransitStop(id, name, lat, lon, operator)
                        }
                        stopDepth = -1
                    }
                }
                event = parser.next()
            }
        } finally {
            input.close()
        }
        check(result.isNotEmpty()) { "Nessuna fermata valida trovata nel dataset ${operator.displayName}" }
        return result.sortedBy { it.name.lowercase() }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 45_000
        private const val MAX_COMPRESSED_BYTES = 30L * 1024L * 1024L
        private const val CACHE_TTL_MS = 24L * 60L * 60L * 1000L
        private const val USER_AGENT = "NaviGo/0.5 Android - https://github.com/michelera37-lang/NaviGo"
    }
}
