package app.ontime.text

import android.content.Context
import androidx.glance.layout.size
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToLong
import app.ontime.R
import app.ontime.rules.Alert
import app.ontime.rules.Approach
import app.ontime.rules.Boarding
import app.ontime.rules.CardView
import app.ontime.rules.Catch
import app.ontime.rules.Empty
import app.ontime.rules.Favorite
import app.ontime.rules.Near
import app.ontime.rules.Stale

private val clock = DateTimeFormatter.ofPattern("HH:mm")
internal fun hm(t: Long) = clock.format(Instant.ofEpochSecond(t).atZone(ZoneId.systemDefault()))

/** Describes why the times are outdated, e.g. "Nincs internetkapcsolat · utolsó frissítés 14:32". */
internal fun staleText(c: Context, s: Stale): String =
    if (s.error != null) c.getString(R.string.stale_err, s.error, hm(s.since)) else c.getString(R.string.stale_old, hm(s.since))

internal fun minsTo(t: Long, now: Long) = maxOf(0L, ((t - now) / 60.0).roundToLong())

/** Formats the time left: "now", "3 min", or the time of day from one hour on. */
internal fun countdown(c: Context, t: Long, now: Long): String {
    val m = minsTo(t, now)
    return when {
        m == 0L -> c.getString(R.string.now)
        m < 60 -> c.getString(R.string.min_short, m.toInt())
        else -> hm(t)
    }
}

/** Lists later departures, e.g. "then in 14 and 21 minutes" or "then in 50 minutes and at 18:05". */
internal fun thenText(c: Context, times: List<Long>, now: Long): String {
    val (soon, later) = times.partition { minsTo(it, now) < 60 }
    fun and(parts: List<String>) = if (parts.size <= 1) parts.joinToString("") else
        parts.dropLast(1).joinToString(c.getString(R.string.list_sep)) + c.getString(R.string.and_sep) + parts.last()
    val inMins = if (soon.isEmpty()) null else {
        val ms = soon.map { minsTo(it, now) }
        // The singular applies only to a single departure in 1 minute
        c.resources.getQuantityString(R.plurals.then_in, if (ms.size == 1) ms[0].toInt() else 2, and(ms.map { "$it" }))
    }
    val at = if (later.isEmpty()) null else c.getString(R.string.then_at, and(later.map { hm(it) }))
    return c.getString(R.string.then, listOfNotNull(inMins, at).joinToString(c.getString(R.string.then_join)))
}

/** Describes the walk, e.g. "~7 min walk" for an estimate; null if unknown. */
internal fun walkText(c: Context, b: Boarding?): String? = when {
    b == null -> null
    b.atStop -> c.getString(R.string.w_at_stop)
    else -> b.walk?.let { c.getString(if (b.walkEst) R.string.walk_min_est else R.string.walk_min, maxOf(1L, (it / 60.0).roundToLong()).toInt()) }
}

/** Describes the boarding stop and the walk, for cards with several stops. */
internal fun fromText(c: Context, b: Boarding): String = listOfNotNull(b.name, walkText(c, b)).joinToString(" · ")

/** Title of a card: the stop, or the direction if it has several. */
internal fun favTitle(c: Context, f: Favorite): String {
    val names = f.stops.map { it.name }.distinct()
    val dirs = f.stops.map { it.dir }.filter { it.isNotBlank() }.distinct()
    return if (names.size == 1 || dirs.isEmpty()) c.getString(R.string.from_stop, names.firstOrNull().orEmpty())
    else "→ " + dirs.take(3).joinToString(" / ") { it.removePrefix("→ ") } + if (dirs.size > 3) " …" else ""
}

/** Detail shown where cards are selected or edited: the direction, or the number of stops. */
internal fun favDetail(c: Context, f: Favorite): String =
    if (f.stops.size == 1) f.stops[0].dir else c.resources.getQuantityString(R.plurals.card_stops, f.stops.size, f.stops.size)

/** Subtitle of a card: the current stop if not in the title, whether it is the nearest, and the walk. */
internal fun whereText(c: Context, v: CardView): List<String> = listOfNotNull(
    if (v.sample) c.getString(R.string.w_sample) else null,
    v.stopNow?.let { c.getString(R.string.from_stop, it) },
    if (v.oldPosition != null) null else when (v.near) {
        Near.NOT -> null
        Near.NO_LOCATION -> c.getString(R.string.w_allow_loc)
        Near.UNKNOWN -> c.getString(R.string.w_loc_unknown)
        Near.NEAREST -> c.getString(R.string.w_nearest)
        Near.NEAREST_SEVERAL -> c.getString(R.string.w_nearest_many)
    },
    walkText(c, v.only),
)

/** Age of an outdated position, or a request to tap. */
internal fun positionText(c: Context, v: CardView): String? = v.oldPosition?.let { p ->
    p.minutes?.let { c.getString(R.string.w_position_age, it) } ?: c.getString(R.string.w_position_tap)
}

/** Lists later departures, labelled with the line if they differ. */
internal fun laterText(c: Context, v: CardView, l: List<Catch>, now: Long): String? = when {
    l.isEmpty() -> null
    v.mixed -> l.joinToString(" · ") { "${it.dep.sn}: ${countdown(c, it.dep.t, now)}" }
    else -> thenText(c, l.map { it.dep.t }, now)
}

/** Describes why no departure is shown. */
internal fun emptyText(c: Context, e: Empty): String = c.getString(
    when (e) {
        Empty.LOADING -> R.string.w_loading
        Empty.NO_LIVE -> R.string.w_no_live
        Empty.TOO_LATE -> R.string.w_too_late
        Empty.NO_DEPARTURES -> R.string.w_no_deps
    },
)

// Alert texts in the app's language, falling back to the other one
private fun en(c: Context) = c.getString(R.string.lang_code) == "en"
fun Alert.title(c: Context) = if (en(c)) titleEn.ifEmpty { titleHu } else titleHu.ifEmpty { titleEn }
fun Alert.text(c: Context) = if (en(c)) textEn.ifEmpty { textHu } else textHu.ifEmpty { textEn }

/** Distance of an approaching vehicle, e.g. "2 megállónyira". */
fun approachText(c: Context, a: Approach): String =
    if (a.away == 0) c.getString(R.string.veh_here) else c.resources.getQuantityString(R.plurals.veh_away, a.away, a.away)
