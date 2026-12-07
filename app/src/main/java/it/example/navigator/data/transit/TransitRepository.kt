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
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser

private data class NetexNode(
    val name: String,
    val attributes: Map<String, String>,
    val text: String,
    val children: List<NetexNode>,
) {
    fun child(name: String): NetexNode? = children.firstOrNull { it.name == name }
    fun value(name: String): String? = child(name)?.text?.trim()?.takeIf(String::isNotEmpty)
    fun descendants(name: String): List<NetexNode> =
        children.flatMap { child -> listOfNotNull(child.takeIf { it.name == name }) + child.descendants(name) }
    fun ref(name: String): String? = child(name)?.attributes?.get("ref")
}

private data class ScheduledPoint(val id: String, val publicCode: String)
private data class PatternPoint(val id: String, val scheduledPointRef: String, val order: Int)
private data class NetexPattern(
    val id: String,
    val name: String,
    val lineRef: String,
    val points: List<PatternPoint>,
)
private data class PassingTime(
    val stopPointInPatternRef: String,
    val arrival: LocalTime?,
    val departure: LocalTime?,
)
private data class NetexJourney(
    val id: String,
    val patternRef: String,
    val dayTypeRefs: List<String>,
    val passingTimes: List<PassingTime>,
)
private data class OperatingPeriod(
    val from: LocalDate,
    val to: LocalDate,
    val validBits: String,
)
private data class DayType(
    val weekdays: Set<DayOfWeek>,
)
private data class TransitNetwork(
    val stops: List<TransitStop>,
    val lines: Map<String, TransitLine>,
    val scheduledPoints: Map<String, ScheduledPoint>,
    val patterns: Map<String, NetexPattern>,
    val journeys: List<NetexJourney>,
    val dayTypes: Map<String, DayType>,
    val assignments: Map<String, List<String>>,
    val operatingPeriods: Map<String, OperatingPeriod>,
)

class TransitRepository(context: Context) {
    private val cacheDir = File(context.applicationContext.cacheDir, "transit-netex").apply { mkdirs() }
    private val networks = mutableMapOf<TransitOperator, Pair<Long, TransitNetwork>>()

    suspend fun getStops(operator: TransitOperator, forceRefresh: Boolean = false): List<TransitStop> =
        withContext(Dispatchers.IO) { network(operator, forceRefresh).stops }

    suspend fun getStopDetails(
        operator: TransitOperator,
        stop: TransitStop,
        date: LocalDate,
        forceRefresh: Boolean = false,
    ): TransitStopDetails = withContext(Dispatchers.IO) {
        val data = network(operator, forceRefresh)
        val matchingScheduledIds = data.scheduledPoints.values
            .filter { it.publicCode == stop.privateCode }
            .map { it.id }
            .toSet()
        val servedLines = data.patterns.values
            .filter { pattern -> pattern.points.any { it.scheduledPointRef in matchingScheduledIds } }
            .mapNotNull { data.lines[it.lineRef] }
            .distinctBy { it.id }
            .sortedBy { it.publicCode }
        val departures = mutableListOf<TransitDeparture>()
        data.journeys.forEach { journey ->
            val pattern = data.patterns[journey.patternRef] ?: return@forEach
            if (!runsOn(journey.dayTypeRefs, date, data)) return@forEach
            val line = data.lines[pattern.lineRef] ?: return@forEach
            val pointById = pattern.points.associateBy { it.id }
            journey.passingTimes.forEach { passing ->
                val patternPoint = pointById[passing.stopPointInPatternRef] ?: return@forEach
                if (patternPoint.scheduledPointRef !in matchingScheduledIds) return@forEach
                departures += TransitDeparture(
                    journeyId = journey.id,
                    line = line,
                    direction = directionFrom(pattern.name),
                    departure = passing.departure ?: passing.arrival,
                    arrival = passing.arrival,
                    stopSequence = patternPoint.order,
                )
            }
        }
        val ordered = departures.distinctBy { it.journeyId to it.stopSequence }
            .sortedWith(compareBy<TransitDeparture>({ it.departure ?: LocalTime.MAX }, { it.line.publicCode }))
        TransitStopDetails(
            stop = stop,
            lines = servedLines,
            departures = ordered,
            serviceDate = date,
        )
    }

    private fun network(operator: TransitOperator, forceRefresh: Boolean): TransitNetwork {
        val archive = File(cacheDir, "${operator.name.lowercase()}.xml.gz")
        val isFresh = archive.isFile && System.currentTimeMillis() - archive.lastModified() < CACHE_TTL_MS
        if (forceRefresh || !isFresh) download(operator, archive)
        val modified = archive.lastModified()
        networks[operator]?.takeIf { it.first == modified }?.let { return it.second }
        return parseNetwork(operator, archive).also { networks[operator] = modified to it }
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
            check(connection.contentLengthLong <= MAX_COMPRESSED_BYTES) { "Archivio NeTEx troppo grande" }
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
            GZIPInputStream(BufferedInputStream(FileInputStream(temporary))).use { it.read() }
            Files.move(temporary.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
            networks.remove(operator)
        } catch (error: Exception) {
            temporary.delete()
            throw error
        } finally {
            connection.disconnect()
        }
    }

    private fun parseNetwork(operator: TransitOperator, archive: File): TransitNetwork {
        val stopPlaces = mutableListOf<TransitStop>()
        val lines = mutableMapOf<String, TransitLine>()
        val scheduledPoints = mutableMapOf<String, ScheduledPoint>()
        val patterns = mutableMapOf<String, NetexPattern>()
        val journeys = mutableListOf<NetexJourney>()
        val dayTypes = mutableMapOf<String, DayType>()
        val assignments = mutableMapOf<String, MutableList<String>>()
        val operatingPeriods = mutableMapOf<String, OperatingPeriod>()

        GZIPInputStream(BufferedInputStream(FileInputStream(archive))).use { input ->
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                setInput(input, "UTF-8")
            }
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType != XmlPullParser.START_TAG) continue
                val name = parser.name.substringAfter(':')
                if (name !in TARGET_ELEMENTS) continue
                val node = readNode(parser)
                val id = node.attributes["id"] ?: continue
                when (name) {
                    "StopPlace" -> {
                        val privateCode = node.value("PrivateCode").orEmpty()
                        val pos = node.descendants("pos").firstOrNull()?.text
                            ?.let(::parseNetexCoordinatePair)
                        val lat = pos?.first ?: node.descendants("Latitude").firstOrNull()?.text?.toDoubleOrNull()
                        val lon = pos?.second ?: node.descendants("Longitude").firstOrNull()?.text?.toDoubleOrNull()
                        if (privateCode.isNotBlank() && lat != null && lon != null) {
                            stopPlaces += TransitStop(
                                id, node.value("Name") ?: node.value("ShortName") ?: privateCode,
                                lat, lon, operator, privateCode,
                            )
                        }
                    }
                    "Line" -> {
                        lines[id] = TransitLine(
                            id, node.value("PublicCode") ?: node.value("ShortName") ?: id.substringAfterLast(':'),
                            node.value("Name") ?: "", node.value("TransportMode") ?: "", operator,
                        )
                    }
                    "ScheduledStopPoint" -> {
                        scheduledPoints[id] = ScheduledPoint(id, node.value("PublicCode") ?: "")
                    }
                    "ServiceJourneyPattern" -> {
                        val lineRef = node.descendants("LineRef").firstOrNull()?.attributes?.get("ref").orEmpty()
                        val points = node.descendants("StopPointInJourneyPattern").map { point ->
                            PatternPoint(
                                point.attributes["id"].orEmpty(),
                                point.ref("ScheduledStopPointRef").orEmpty(),
                                point.attributes["order"]?.toIntOrNull() ?: Int.MAX_VALUE,
                            )
                        }.sortedBy { it.order }
                        patterns[id] = NetexPattern(id, node.value("Name").orEmpty(), lineRef, points)
                    }
                    "ServiceJourney" -> {
                        val patternRef = node.ref("ServiceJourneyPatternRef").orEmpty()
                        val dayRefs = node.descendants("DayTypeRef").mapNotNull { it.attributes["ref"] }
                        val passing = node.descendants("TimetabledPassingTime").map { time ->
                            PassingTime(
                                time.ref("StopPointInJourneyPatternRef").orEmpty(),
                                time.value("ArrivalTime")?.let(::parseTime),
                                time.value("DepartureTime")?.let(::parseTime),
                            )
                        }
                        if (patternRef.isNotBlank()) journeys += NetexJourney(id, patternRef, dayRefs, passing)
                    }
                    "DayType" -> {
                        val weekdays = node.descendants("DaysOfWeek").flatMap { day ->
                            day.text.split(Regex("[,\\s]+")).mapNotNull { value ->
                                runCatching { DayOfWeek.valueOf(value.trim().uppercase()) }.getOrNull()
                            }
                        }.toSet()
                        dayTypes[id] = DayType(weekdays)
                    }
                    "DayTypeAssignment" -> {
                        val dayRef = node.ref("DayTypeRef")
                        val periodRef = node.ref("OperatingPeriodRef")
                        if (dayRef != null && periodRef != null) assignments.getOrPut(dayRef) { mutableListOf() }.add(periodRef)
                    }
                    "UicOperatingPeriod" -> {
                        val from = node.value("FromDate")?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                        val to = node.value("ToDate")?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                        val bits = node.value("ValidDayBits").orEmpty()
                        if (from != null && to != null) operatingPeriods[id] = OperatingPeriod(from, to, bits)
                    }
                }
            }
        }
        check(stopPlaces.isNotEmpty()) { "Nessuna fermata valida trovata nel dataset ${operator.displayName}" }
        check(lines.isNotEmpty() && patterns.isNotEmpty() && journeys.isNotEmpty()) {
            "Il dataset ${operator.displayName} non contiene linee o orari leggibili"
        }
        return TransitNetwork(
            stopPlaces.sortedBy { it.name.lowercase() }, lines, scheduledPoints, patterns,
            journeys, dayTypes, assignments.mapValues { it.value.toList() }, operatingPeriods,
        )
    }

    private fun readNode(parser: XmlPullParser): NetexNode {
        val name = parser.name.substringAfter(':')
        val attributes = buildMap {
            for (index in 0 until parser.attributeCount) put(
                parser.getAttributeName(index).substringAfter(':'),
                parser.getAttributeValue(index),
            )
        }
        val children = mutableListOf<NetexNode>()
        val text = StringBuilder()
        while (true) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> children += readNode(parser)
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> text.append(parser.text)
                XmlPullParser.END_TAG -> return NetexNode(name, attributes, text.toString(), children)
                XmlPullParser.END_DOCUMENT -> return NetexNode(name, attributes, text.toString(), children)
            }
        }
    }

    private fun runsOn(dayTypeRefs: List<String>, date: LocalDate, data: TransitNetwork): Boolean {
        return dayTypeRefs.any { dayTypeId ->
            val dayType = data.dayTypes[dayTypeId] ?: return@any false
            if (dayType.weekdays.isNotEmpty() && date.dayOfWeek !in dayType.weekdays) return@any false
            data.assignments[dayTypeId].orEmpty().any { periodId ->
                val period = data.operatingPeriods[periodId] ?: return@any false
                if (date.isBefore(period.from) || date.isAfter(period.to)) return@any false
                val index = ChronoUnit.DAYS.between(period.from, date).toInt()
                period.validBits.getOrNull(index) == '1'
            }
        }
    }

    private fun directionFrom(name: String): String {
        val match = Regex("(?i)\\ba\\s*:\\s*(.+?)(?:\\s*\\(\\d+\\s*ferm\\.?.*)?$").find(name)
        return match?.groupValues?.getOrNull(1)?.trim()?.takeIf(String::isNotBlank) ?: name
    }

    private fun parseTime(value: String): LocalTime? =
        runCatching { LocalTime.parse(value.trim().take(8)) }.getOrNull()

    companion object {
        private val TARGET_ELEMENTS = setOf(
            "StopPlace", "Line", "ScheduledStopPoint", "ServiceJourneyPattern",
            "ServiceJourney", "DayType", "DayTypeAssignment", "UicOperatingPeriod",
        )
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 60_000
        private const val MAX_COMPRESSED_BYTES = 30L * 1024L * 1024L
        private const val CACHE_TTL_MS = 24L * 60L * 60L * 1000L
        private const val USER_AGENT = "NaviGo/0.6 Android - https://github.com/michelera37-lang/NaviGo"
    }
}
