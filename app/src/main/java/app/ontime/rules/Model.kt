package app.ontime.rules

import kotlinx.serialization.Serializable

/**
 * A boarding stop: one platform and thus one direction.
 *
 * [dir] is the destination displayed when the stop was added, [walkMin] the walk set by the user. [lat], [lon] and
 * [routes] (ids of all lines stopping here) are provided by BKK.
 */
data class Stop(
    val id: String, val name: String, val dir: String = "", val lat: Double? = null, val lon: Double? = null,
    val walkMin: Int? = null, val routes: List<String> = emptyList(),
)

/**
 * A line on a card. [id] is its kind and number, [routeId] is BKK's id, [at] the ids of the boarding stops on the card, [path] the route if
 * known.
 */
data class Line(val id: LineId, val routeId: String = "", val at: List<String> = emptyList(),
    val path: Path? = null,
) {
    val sn get() = id.sn
    /** BKK route id, stable when a line is renumbered; empty if unknown. */
    val route get() = routeId.ifEmpty { LineTable[id]?.route ?: "" }

    /** Whether a departure belongs to this line, matched by route id or by number. */
    fun runs(r: String, line: LineId) = (r.isNotEmpty() && r == route) || line == id
}

/**
 * A card: one or more lines, each with one or more boarding stops.
 *
 * One stop with several lines represents a hub; all stops of a line in one direction represent the whole line.
 * Each line is shown from its nearest stop (see [boardings]). Combines the user's selection ([SavedCard]) with BKK
 * data ([Facts]).
 */
data class Favorite(val id: String = "", val stops: List<Stop> = emptyList(), val lines: List<Line> = emptyList()) {
    fun stopsOf(l: Line) = stops.filter { it.id in l.at }

    /** Whether the displayed stop depends on the position. */
    val follows get() = lines.any { it.at.size > 1 }

    /** Returns the card with [line] boarding at exactly the [ticked] stops; none removes the line. */
    fun withLine(line: Line, ticked: List<Stop>): Favorite {
        val l = line.copy(at = ticked.map { it.id })
        val lines = (if (lines.any { it.id == l.id }) lines.map { if (it.id == l.id) l else it } else lines + l).filter { it.at.isNotEmpty() }
        return copy(stops = (stops + ticked).distinctBy { it.id }.filter { s -> lines.any { s.id in it.at } }, lines = lines)
    }

    /** Returns the part stored as the user's selection. */
    fun saved() = SavedCard(
        id, stops.map { SavedStop(it.id, it.name, it.dir, it.walkMin) }, lines.map { SavedLine(it.id.kind, it.sn, it.routeId, it.at) },
    )
}

/** Combines the user's cards with BKK data. */
fun joined(cards: List<SavedCard>, facts: Facts): List<Favorite> = cards.map { f ->
    Favorite(f.id, f.stops.map { s ->
        val k = facts.stops[s.id] ?: StopFacts()
        Stop(s.id, s.name, s.dir, k.lat, k.lon, s.walkMin, k.routes)
    }, f.lines.map { l ->
        Line(LineId(l.type, l.sn), l.routeId, l.at).let { it.copy(path = facts.paths[it.id]?.takeIf { p -> p.stops.containsAll(l.at) }) }
    })
}

/** A stop on a route. */
@Serializable
data class Pass(val id: String, val name: String)

/**
 * Routes of a line through the user's [stops], complete and in order.
 *
 * Usually one per direction, more if no single route covers all stops. [asked] is the time of the request in epoch
 * seconds.
 */
@Serializable
data class Path(val asked: Long, val stops: List<String>, val routes: List<List<Pass>>) {
    /** Routes rarely change, so they are refreshed weekly. */
    fun old(now: Long) = now - asked > 7 * 24 * 3600

    /**
     * Returns up to [max] stops around stop [id]: mainly those ahead, preceded by one, or two from a [max] of six.
     * Near the terminus more preceding stops are included.
     */
    fun around(id: String, max: Int): Around? {
        val r = routes.firstOrNull { r -> r.any { it.id == id } } ?: return null
        val i = r.indexOfFirst { it.id == id }
        val behind = minOf(i, if (max >= 6) 2 else 1)
        val to = minOf(r.size, i + max - behind)
        val from = maxOf(0, to - max)
        return Around(r.subList(from, to).map { it.name }, i - from, moreBefore = from > 0, moreAfter = to < r.size)
    }

    companion object {
        /** Selects the fewest routes from [all] that cover the stops [at], preferring those with most matches. */
        fun of(all: List<List<Pass>>, at: List<String>, now: Long): Path {
            val left = at.toMutableSet()
            val keep = mutableListOf<List<Pass>>()
            while (left.isNotEmpty()) {
                // The last stop is arrival only
                val best = all.maxByOrNull { r -> r.dropLast(1).count { it.id in left } } ?: break
                if (!left.removeAll(best.dropLast(1).map { it.id }.toSet())) break
                keep += best
            }
            return Path(now, at, keep)
        }
    }
}

/**
 * Section of a route, shown as a strip. [here] is the index of the boarding stop; [moreBefore] and [moreAfter] tell
 * whether the route continues. [vehicle] is the position of the approaching vehicle, e.g. 0.5 between the first two
 * stops, or null if there is none.
 */
data class Around(val names: List<String>, val here: Int, val moreBefore: Boolean, val moreAfter: Boolean, val vehicle: Double? = null) {
    /** Whether the line continues above or below stop [i]. */
    fun above(i: Int) = i > 0 || moreBefore
    fun below(i: Int) = i < names.size - 1 || moreAfter
}

/** Returns the lines serving at least half of [stops], each with the stops it serves. */
fun linesAlong(stops: List<Stop>): List<Line> =
    stops.flatMap { it.routes }.distinct().mapNotNull { LineTable.byRoute[it] }
        .map { i -> Line(i.id, i.route, stops.filter { i.route in it.routes }.map { it.id }) }
        .filter { it.at.size * 2 >= stops.size }

/** A departure. [trip] is BKK's trip id, used to follow a vehicle; [stop] is the id of its stop. */
@Serializable
data class Dep(
    val t: Long, val live: Boolean, val delay: Long, val trip: String = "",
    val type: Kind, val sn: String, val head: String = "", val stop: String = "",
) {
    val line get() = LineId(type, sn)
}

/** A stop currently used for boarding, with the [lines] boarded there. */
@Serializable
data class Boarding(
    val id: String,
    val name: String,
    val lines: List<LineId>,
    /** Walk in seconds, set by the user or estimated; null if unknown. */
    val walkS: Long? = null,
    /** Whether [walkS] is estimated from the position. */
    val walkEst: Boolean = false,
    /** Whether the phone is at the stop. */
    val atStop: Boolean = false,
    /** Whether the stop was selected as the nearest of several. */
    val near: Boolean = false,
) {
    /** The walk to take into account; null at the stop or if unknown. */
    val walk get() = walkS?.takeIf { it > 0 && !atStop }
}

/** Departures of a card's lines from the stops in [from], by time. */
@Serializable
data class Board(
    val updated: Long,
    val deps: List<Dep>,
    val error: String? = null,
    val sample: Boolean = false,
    val from: List<Boarding> = emptyList(),
    /** Alerts in force for these lines. */
    val alerts: List<Alert> = emptyList(),
    /** Consecutive syncs that failed because of BKK, and the time of the last one. */
    val fails: Int = 0,
    val tried: Long = 0,
)

/** A BKK service alert in both languages. */
@Serializable
data class Alert(
    val id: String,
    val titleHu: String,
    val titleEn: String,
    val textHu: String,
    val textEn: String,
    val url: String,
    val start: Long,
    /** Null if open-ended. */
    val end: Long? = null,
    val routeIds: List<String> = emptyList(),
    /** The user's lines it applies to. */
    val lines: List<LineId> = emptyList(),
) {
    fun activeAt(t: Long) = start <= t && (end == null || end >= t)
}

/** Result of the last sync; times in epoch seconds, 0 = never. */
data class SyncStatus(val okAt: Long, val failedAt: Long, val error: String?, val busy: Boolean) {
    val failed get() = error != null && failedAt >= okAt
}

/** Alerts by route id, fetched at [at] (epoch seconds). */
@Serializable
data class AlertCache(val at: Long, val byRoute: Map<String, List<Alert>>)
