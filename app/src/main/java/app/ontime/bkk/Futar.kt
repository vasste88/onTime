package app.ontime.bkk

import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import app.ontime.R
import app.ontime.rules.Alert
import app.ontime.rules.Bkk
import app.ontime.rules.FoundStop
import app.ontime.rules.Journey
import app.ontime.rules.Kind
import app.ontime.rules.Line
import app.ontime.rules.LineId
import app.ontime.rules.Pass
import app.ontime.rules.Place
import app.ontime.rules.Pos
import app.ontime.rules.RawDep
import app.ontime.rules.Step
import app.ontime.rules.StopDepartures
import app.ontime.rules.Vehicle
import app.ontime.rules.journeyOf
import app.ontime.rules.vehiclePos

/** Error reported by BKK. [res] with [arg] is the message to show, or 0 to show BKK's own message. */
class ApiException(msg: String, @androidx.annotation.StringRes val res: Int = 0, val arg: Any? = null) : Exception(msg)

/** Client for the BKK FUTÁR open data API (https://opendata.bkk.hu). */
object Futar {
    private const val API = "https://futar.bkk.hu/api/query/v1/ws/otp/api/where/"

    private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull ?: ""
    private fun JsonObject.long(k: String) = (this[k] as? JsonPrimitive)?.longOrNull
    private fun JsonObject.strings(k: String) =
        (this[k] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
    /** Returns one language of a {"translations": {"hu": …, "en": …}} object. */
    private fun JsonObject.tr(k: String, lang: String) =
        ((this[k] as? JsonObject)?.get("translations") as? JsonObject)?.str(lang).orEmpty()
    /** Converts an HTML fragment to plain text. */
    private fun plain(html: String) = if (html.isBlank()) "" else
        android.text.Html.fromHtml(html, android.text.Html.FROM_HTML_MODE_COMPACT).toString()
            .replace(Regex("\\s+"), " ").replace(" .", ".").trim()

    private fun alertOf(id: String, a: JsonObject) = Alert(
        id = id,
        titleHu = a.tr("header", "hu").trim(), titleEn = a.tr("header", "en").trim(),
        textHu = plain(a.tr("description", "hu")), textEn = plain(a.tr("description", "en")),
        url = (a["url"] as? JsonObject)?.str("someTranslation").orEmpty(),
        start = a.long("start") ?: 0, end = a.long("end"),
        routeIds = a.strings("routeIds"),
    )

    /** Performs an API call; [quick] uses short timeouts. */
    private suspend fun call(key: String, path: String, params: Map<String, String>, quick: Boolean = false, more: List<Pair<String, String>> = emptyList()): JsonObject =
        withContext(Dispatchers.IO) {
            val all = params + mapOf("key" to key, "version" to "3", "appVersion" to "ontime-android-1")
            val q = (all.toList() + more).joinToString("&") { (k, v) ->
                URLEncoder.encode(k, "UTF-8") + "=" + URLEncoder.encode(v, "UTF-8")
            }
            val answer = httpGet("$API$path?$q", if (quick) 3_000 else 10_000, if (quick) 4_000 else 15_000)
            if (answer.code == 401) throw ApiException("API key refused", R.string.err_key_refused)
            if (answer.code != 200) throw ApiException("BKK API error ${answer.code}", R.string.err_api, answer.code)
            val o = Json.parseToJsonElement(answer.body) as? JsonObject ?: throw ApiException("Unexpected answer from BKK", R.string.err_unexpected)
            val status = o.str("status")
            if (status.isNotEmpty() && status != "OK") throw ApiException(o.str("text").ifEmpty { status })
            o
        }

    /** Reads a references section (routes, trips, stops), which BKK returns either as a map by id or as a list. */
    private fun refMap(refs: JsonObject?, kind: String): Map<String, JsonObject> =
        when (val r = refs?.get(kind)) {
            is JsonArray -> r.mapNotNull { it as? JsonObject }.associateBy { it.str("id") }
            is JsonObject -> r.mapNotNull { (k, v) -> (v as? JsonObject)?.let { k to it } }.toMap()
            else -> emptyMap()
        }

    private fun JsonObject.double(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()

    /** Returns the alerts of the given routes by route id, including routes without current service. */
    suspend fun routeAlerts(key: String, routes: Collection<String>): Map<String, List<Alert>> =
        parseRouteAlerts(
            call(key, "multi-route-details.json", mapOf("includeReferences" to "alerts"), more = routes.map { "routeId" to it }),
        )

    internal fun parseRouteAlerts(j: JsonObject): Map<String, List<Alert>> {
        val data = j["data"] as? JsonObject ?: throw ApiException("Unexpected answer from BKK", R.string.err_unexpected)
        val alerts = refMap(data["references"] as? JsonObject, "alerts").mapValues { (id, a) -> alertOf(id, a) }
        return (data["list"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
            .associate { r -> r.str("id") to r.strings("alertIds").mapNotNull { alerts[it] } }
    }

    /** Returns the departures from a stop within the next 2 hours. */
    suspend fun departuresAt(key: String, stopId: String, quick: Boolean = false): StopDepartures {
        val j = call(
            key, "arrivals-and-departures-for-stop.json", mapOf(
                "stopId" to stopId, "minutesBefore" to "0", "minutesAfter" to "120",
                "onlyDepartures" to "true", "limit" to "100", "includeReferences" to "routes,trips,stops,alerts",
            ), quick,
        )
        return parseDepartures(j, stopId)
    }

    internal fun parseDepartures(j: JsonObject, stopId: String): StopDepartures {
        val data = j["data"] as? JsonObject ?: return StopDepartures(emptyList(), null, null)
        val refs = data["references"] as? JsonObject
        val routes = refMap(refs, "routes")
        val trips = refMap(refs, "trips")
        val me = refMap(refs, "stops")[stopId]
        val alerts = refMap(refs, "alerts").mapValues { (id, a) -> alertOf(id, a) }
        val times = (data["entry"] as? JsonObject)?.get("stopTimes") as? JsonArray
            ?: return StopDepartures(emptyList(), me?.double("lat"), me?.double("lon"), alerts, routes = me?.strings("routeIds").orEmpty())
        val canceled = mutableSetOf<String>()
        val deps = times.mapNotNull { el ->
            val s = el as? JsonObject ?: return@mapNotNull null
            if ((s["canceled"] as? JsonPrimitive)?.contentOrNull == "true") {
                canceled += s.str("tripId")
                return@mapNotNull null
            }
            val trip = trips[s.str("tripId")] ?: return@mapNotNull null
            val r = routes[trip.str("routeId")] ?: return@mapNotNull null
            val kind = Kind.of(r.str("type")) ?: return@mapNotNull null
            val sched = s.long("departureTime") ?: s.long("arrivalTime")
            val pred = s.long("predictedDepartureTime") ?: s.long("predictedArrivalTime")
            val t = pred ?: sched ?: return@mapNotNull null
            RawDep(
                LineId(kind, r.str("shortName")), s.str("stopHeadsign").ifEmpty { trip.str("tripHeadsign") },
                t, pred != null, if (pred != null && sched != null) pred - sched else 0,
                r.str("id"), s.str("tripId"), s.strings("alertIds"),
            )
        }.sortedBy { it.t }
        return StopDepartures(deps, me?.double("lat"), me?.double("lon"), alerts, canceled, me?.strings("routeIds").orEmpty())
    }

    private suspend fun routeOf(key: String, line: LineId): String? {
        val found = call(key, "search.json", mapOf("query" to line.sn, "includeReferences" to "routes"))
        val routes = refMap((found["data"] as? JsonObject)?.get("references") as? JsonObject, "routes")
        return routes.entries.firstOrNull { (_, r) -> r.str("type") == line.kind.name && r.str("shortName") == line.sn }?.key
    }

    /** One direction of a line with its stops in order. */
    data class Direction(val head: String, val stops: List<FoundStop>)

    /**
     * Returns the stops of a line by direction, in route order.
     *
     * Each stop is listed once, under the first route variant that contains it, so shortened runs do not repeat
     * stops. The last stop of a direction is omitted, as nothing departs from it.
     */
    suspend fun lineStops(key: String, line: Line): List<Direction> {
        val seen = mutableSetOf<String>()
        val byHead = linkedMapOf<String, MutableList<FoundStop>>()
        // The last stop is arrival only
        variants(key, line).forEach { (head, stops) ->
            stops.dropLast(1).forEach { if (seen.add(it.id)) byHead.getOrPut(head) { mutableListOf() }.add(it) }
        }
        return byHead.map { (h, l) -> Direction(h, l) }
    }

    /** Returns the complete routes of a line, one per variant. */
    suspend fun linePaths(key: String, line: Line): List<List<Pass>> =
        variants(key, line).map { (_, stops) -> stops.map { Pass(it.id, it.name) } }

    private suspend fun variants(key: String, line: Line): List<Pair<String, List<FoundStop>>> {
        val routeId = line.route.ifEmpty { routeOf(key, line.id) ?: return emptyList() }
        val j = call(key, "route-details.json", mapOf("routeId" to routeId, "includeReferences" to "stops"))
        val data = j["data"] as? JsonObject ?: return emptyList()
        val stops = refMap(data["references"] as? JsonObject, "stops")
        val variants = ((data["entry"] as? JsonObject)?.get("variants") as? JsonArray)?.mapNotNull { it as? JsonObject } ?: return emptyList()
        return variants.map { v ->
            v.str("headsign") to v.strings("stopIds").mapNotNull { id ->
                val st = stops[id] ?: return@mapNotNull null
                FoundStop(id, st.str("name"), st.strings("routeIds"), st.double("lat"), st.double("lon"))
            }
        }
    }

    /** Plans the way from a position to a place. Only coordinates are sent, not the name or address of the place. */
    suspend fun plan(key: String, from: Pos, to: Place): List<Journey> = parsePlan(
        call(
            key, "plan-trip.json", mapOf(
                "fromPlace" to "from::${from.lat},${from.lon}", "toPlace" to "to::${to.lat},${to.lon}",
                "mode" to "TRANSIT,WALK", "numItineraries" to "5", "showIntermediateStops" to "true",
                "includeReferences" to "false",
            ),
        ),
    )

    internal fun parsePlan(j: JsonObject): List<Journey> {
        val plan = ((j["data"] as? JsonObject)?.get("entry") as? JsonObject)?.get("plan") as? JsonObject
            ?: throw ApiException("Unexpected answer from BKK", R.string.err_unexpected)
        return (plan["itineraries"] as? JsonArray).orEmpty().mapNotNull { i ->
            val legs = ((i as? JsonObject)?.get("legs") as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
            journeyOf(legs.map { l ->
                Step(
                    if (l.str("mode") == "WALK") null else LineId(Kind.of(l.str("mode")) ?: Kind.OTHER, l.str("routeShortName")),
                    (l.long("startTime") ?: return@mapNotNull null) / 1000, (l.long("endTime") ?: return@mapNotNull null) / 1000,
                    l.str("headsign"),
                    (l["from"] as? JsonObject)?.str("name").orEmpty(), (l["to"] as? JsonObject)?.str("name").orEmpty(),
                    l.str("realTime") == "true", l.double("distance")?.toInt() ?: 0,
                    (l["intermediateStops"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.str("name") },
                    l.str("tripId"), (l["from"] as? JsonObject)?.str("stopId").orEmpty(),
                )
            })
        }
    }

    /** Returns the position of the vehicle of a trip; null if BKK does not report one. */
    suspend fun vehicle(key: String, tripId: String): Vehicle? = parseVehicle(
        call(key, "trip-details.json", mapOf("tripId" to tripId, "includeReferences" to "false"), quick = true),
    )

    internal fun parseVehicle(j: JsonObject): Vehicle? {
        val trip = (j["data"] as? JsonObject)?.get("entry") as? JsonObject ?: return null
        val v = trip["vehicle"] as? JsonObject ?: return null
        val stops = (trip["stopTimes"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.str("stopId") }
        val to = stops.indexOf(v.str("stopId"))
        if (to < 0) return null
        return Vehicle(
            stops, vehiclePos(to, v.str("status") == "STOPPED_AT", v.long("stopDistancePercent")?.toInt()),
            v.long("lastUpdateTime") ?: return null,
        )
    }

    /** Returns a client that uses the given API key. */
    fun with(key: String): Bkk = object : Bkk {
        override suspend fun departuresAt(stopId: String, quick: Boolean) = departuresAt(key, stopId, quick)
        override suspend fun linePaths(line: Line) = linePaths(key, line)
        override suspend fun routeAlerts(routes: Set<String>) = routeAlerts(key, routes)
        override suspend fun vehicle(trip: String) = vehicle(key, trip)
    }
}
