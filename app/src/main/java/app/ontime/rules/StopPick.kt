package app.ontime.rules

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// Selection of the boarding stop and estimation of the walk

/** A position. [acc] is the accuracy in meters, [time] in epoch milliseconds. */
data class Pos(val lat: Double, val lon: Double, val acc: Float? = null, val time: Long = 0)

/** Distance to a stop in meters; null if its position is unknown. */
fun metersTo(here: Pos, s: Stop): Double? {
    val lat = Math.toRadians(s.lat ?: return null)
    val lon = Math.toRadians(s.lon ?: return null)
    val lat0 = Math.toRadians(here.lat)
    val lon0 = Math.toRadians(here.lon)
    val h = sin((lat - lat0) / 2).pow(2) + cos(lat0) * cos(lat) * sin((lon - lon0) / 2).pow(2)
    return 2 * 6_371_000 * asin(sqrt(h))
}

/** Selected stop; [near] if chosen by distance. */
data class Picked(val stop: Stop?, val near: Boolean)

/**
 * Selects the nearest stop.
 *
 * The previous stop ([prevId]) is kept until another one is at least 150 m closer, to avoid alternating between
 * two stops. Without a position, the previous or the first stop is used.
 */
fun pickStop(stops: List<Stop>, here: Pos?, prevId: String?): Picked {
    if (stops.size <= 1) return Picked(stops.firstOrNull(), false)
    val prev = stops.firstOrNull { it.id == prevId }
    val dist = if (here == null) emptyList() else stops.mapNotNull { s -> metersTo(here, s)?.let { s to it } }
    val (nearest, dNearest) = dist.minByOrNull { it.second } ?: return Picked(prev ?: stops.first(), false)
    val dPrev = dist.firstOrNull { it.first == prev }?.second
    val keep = dPrev != null && dPrev - dNearest < 150
    return Picked(if (keep) prev else nearest, true)
}

/** Walk to a stop in seconds ([s], null if unknown); [est] if estimated. */
data class Walk(val s: Long?, val est: Boolean = false, val atStop: Boolean = false)

/**
 * Determines the walk to a stop:
 * - Within 60 m: at the stop, no walk.
 * - The time set by the user, unless the position is clearly further away than that.
 * - Otherwise an estimate: straight-line distance × 1.3 at 80 m per minute, plus [downS].
 * - Estimates above 30 minutes are discarded, as walking is unlikely.
 *
 * Positions less accurate than 200 m are ignored.
 */
fun walkTo(s: Stop?, here: Pos?, downS: Long = 0): Walk {
    if (s == null) return Walk(null)
    val d = here?.takeIf { it.acc == null || it.acc <= 200f }?.let { metersTo(it, s) }
    if (d != null && d <= 60) return Walk(0, atStop = true)
    val est = d?.let { (it * 1.3 / 80 * 60).toLong() }
    val set = s.walkMin?.let { it * 60L }
    return when {
        set != null && (est == null || est <= set * 3 / 2 + 120) -> Walk(set)
        est == null || est + downS > 30 * 60 -> Walk(null)
        else -> Walk(est + downS, est = true)
    }
}

/** Additional time from street level to the platform for the deep metro lines. */
fun wayDownS(line: LineId): Long = if (line.kind == Kind.SUBWAY && line.sn != "M1") 120 else 0

/** Determines the boarding stop of each line. [was] is the previous result. */
fun boardings(f: Favorite, here: Pos?, was: List<Boarding>): List<Boarding> =
    f.lines.map { l ->
        val stops = f.stopsOf(l)
        // Previous stop of this line, or one shared with another line
        val prev = was.firstOrNull { l.id in it.lines } ?: was.firstOrNull { b -> stops.any { it.id == b.id } }
        l to pickStop(stops, here, prev?.id)
    }.groupBy { it.second.stop }.mapNotNull { (s, g) ->
        val w = walkTo(s ?: return@mapNotNull null, here, g.maxOf { (l, _) -> wayDownS(l.id) })
        Boarding(s.id, s.name, g.map { it.first.id }, w.s, w.est, w.atStop, near = g.any { it.second.near })
    }

/** Returns the card with the nearest stop; [prevId] is kept as in [pickStop]. */
fun nearestFavorite(favs: List<Favorite>, here: Pos?, prevId: String?): String? {
    if (here == null) return null
    val dist = favs.mapNotNull { f -> f.stops.mapNotNull { metersTo(here, it) }.minOrNull()?.let { f.id to it } }
    val best = dist.minByOrNull { it.second } ?: return null
    val prev = dist.firstOrNull { it.first == prevId }
    return if (prev != null && prev.second - best.second < 150) prev.first else best.first
}
