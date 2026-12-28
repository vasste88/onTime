package app.ontime.rules

// Presentation model of a card, shared by the widgets and the app

/** Age of the departure times, shown as the color of the status dot. */
enum class Fresh { UNKNOWN, GOOD, AGING, OLD }

/** A departure that can still be reached, with its boarding stop. */
data class Catch(val dep: Dep, val from: Boarding?) {
    val walkS get() = from?.walk

    /** Time to leave, or null without a walk. */
    val leaveAt get() = walkS?.let { dep.t - it }
}

/**
 * Whether the displayed stop depends on the position: not at all, unavailable without location, position unknown,
 * or nearest for one or several stops.
 */
enum class Near { NOT, NO_LOCATION, UNKNOWN, NEAREST, NEAREST_SEVERAL }

/** The position is outdated. [minutes] is its age, or null if it is too old to be used. */
data class OldPosition(val minutes: Int?)

/** Age from which a position is reported as outdated. */
private const val POSITION_OLD_S = 5 * 60L
/** Age from which a position is no longer used. */
const val POSITION_KEPT_S = 30 * 60L

/**
 * Marks departure times as outdated. [error] is the reason of a failed sync, or null if no sync took place;
 * [since] is the time of the data.
 */
data class Stale(val error: String?, val since: Long)

/** Reason why no departure is shown. */
enum class Empty { LOADING, NO_LIVE, TOO_LATE, NO_DEPARTURES }

/** Current state of a card. */
data class CardView(
    val fav: Favorite,
    /** Reachable departures by time. */
    val next: List<Catch>,
    /** Reason for an empty list, otherwise null. */
    val empty: Empty?,
    val fresh: Fresh,
    val stale: Stale?,
    /** Sample times, used without an API key. */
    val sample: Boolean,
    /** Alerts in force, separated by [AlertFilter] into shown and hidden ones. */
    val alerts: List<Alert>,
    val hiddenAlerts: List<Alert>,
    /** Stops currently used for boarding. */
    val from: List<Boarding>,
    val near: Near,
    val oldPosition: OldPosition?,
    private val reminder: Leave?,
) {
    /** Whether the next departures differ in line or destination, so that each has to be labelled. */
    val mixed = next.take(4).distinctBy { it.dep.line to it.dep.head }.size > 1

    /** Whether departures leave from different stops, so that each has to name its stop. */
    val several get() = from.size > 1
    /** The boarding stop if there is only one. */
    val only get() = from.singleOrNull()
    /** Its name, unless already part of the card's title. */
    val stopNow get() = only?.name?.takeIf { n -> fav.stops.any { it.name != n } }

    /** Route of the next departure's line, if known. */
    val path get() = next.firstOrNull()?.dep?.let { d -> fav.lines.firstOrNull { it.id == d.line }?.path }

    fun reminded(d: Catch) = d.dep.remindedBy(reminder)
}

/** Tolerance for departures that require leaving in the past. */
private const val LATE_OK_S = 30L

/** Returns the departures that can still be reached on foot; without a walk, all that have not left. */
fun catchable(b: Board, now: Long): List<Catch> {
    val from = b.from.associateBy { it.id }
    return b.deps.map { Catch(it, from[it.stop]) }.filter { it.dep.t - (it.walkS ?: 0) > now - LATE_OK_S }
}

/**
 * Creates the presentation model of a card.
 *
 * [nearestCard] is set for widgets showing the nearest card and tells whether it is known. [positionAt] is the
 * time of the last position (0 = none) if it is updated by taps only, otherwise null. [locationOn] tells whether
 * location is available.
 */
fun cardView(
    f: Favorite, b: Board?, now: Long, reminder: Leave? = null, locationOn: Boolean = true, nearestCard: Boolean? = null,
    positionAt: Long? = null, filter: AlertFilter = AlertFilter(),
): CardView {
    val next = b?.let { catchable(it, now) }.orEmpty()
    val from = b?.from.orEmpty()
    val (hidden, alerts) = b?.alerts.orEmpty().filter { it.activeAt(now) }.partition(filter::hides)
    val fresh = b?.let { freshness(it, now) } ?: Fresh.UNKNOWN
    val follows = nearestCard != null || f.follows
    val age = if (follows && locationOn && positionAt != null && positionAt > 0) now - positionAt else 0
    return CardView(
        f, next,
        empty = when {
            b == null -> Empty.LOADING
            next.isNotEmpty() -> null
            b.error != null -> Empty.NO_LIVE
            // Saved times have all passed, e.g. while the screen was off; new ones are being fetched
            now - b.updated > 60 && b.deps.isNotEmpty() -> Empty.LOADING
            b.deps.isNotEmpty() && from.any { it.walk != null } -> Empty.TOO_LATE
            else -> Empty.NO_DEPARTURES
        },
        fresh,
        stale = b?.takeIf { !it.sample && (it.error != null || fresh == Fresh.OLD) }?.let { Stale(it.error, it.updated) },
        sample = b?.sample == true,
        alerts = alerts, hiddenAlerts = hidden,
        from = from,
        near = when {
            !follows -> Near.NOT
            !locationOn -> Near.NO_LOCATION
            !(nearestCard ?: from.any { it.near }) -> Near.UNKNOWN
            from.size > 1 -> Near.NEAREST_SEVERAL
            else -> Near.NEAREST
        },
        oldPosition = if (age < POSITION_OLD_S) null else OldPosition((age / 60).toInt().takeIf { age < POSITION_KEPT_S }),
        reminder = reminder,
    )
}

/** Rates the age of the times by how overdue the next sync is. */
fun freshness(b: Board, now: Long): Fresh {
    val late = now - b.updated - SyncPlan.intervalS(b)
    return when {
        b.sample -> Fresh.UNKNOWN
        late <= 35 -> Fresh.GOOD
        late <= 95 -> Fresh.AGING
        else -> Fresh.OLD
    }
}

/** Whether the reminder [l] belongs to this departure. */
fun Dep.remindedBy(l: Leave?) = l != null && trip.isNotEmpty() && l.trip == trip

/** Creates the reminder for a departure; [leadS] is the lead time in seconds. */
fun leaveFor(f: Favorite, d: Catch, leadS: Long) = Leave(
    d.dep.type, d.dep.sn, d.dep.head,
    d.from?.name ?: f.stops.firstOrNull()?.name.orEmpty(), d.dep.trip, d.dep.t, d.walkS ?: 0, leadS, stopId = d.dep.stop,
)

/** A departure to leave for. If the walk is unknown, [leaveAt] is the time of the departure itself. */
data class NextLeave(val fav: Favorite, val catch: Catch, val leaveAt: Long) {
    val walkKnown get() = catch.leaveAt != null
}

/** The departures of a card that can still be reached, without sample times. */
private fun departures(f: Favorite, boards: Map<String, Board>, now: Long): List<NextLeave> =
    boards[f.id]?.takeIf { !it.sample }?.let { catchable(it, now) }.orEmpty().map { NextLeave(f, it, it.leaveAt ?: it.dep.t) }

/** The departure of the card [id] with the [reminder], otherwise its next one; null if there is none. */
fun nextOf(id: String?, favs: List<Favorite>, boards: Map<String, Board>, now: Long, reminder: Leave? = null): NextLeave? {
    val all = departures(favs.firstOrNull { it.id == id } ?: return null, boards, now)
    return all.firstOrNull { it.catch.dep.remindedBy(reminder) } ?: all.firstOrNull()
}

/** The departure with the [reminder], otherwise the one with the earliest leave time among all cards within the next hour. */
fun nextLeave(favs: List<Favorite>, boards: Map<String, Board>, now: Long, reminder: Leave? = null): NextLeave? {
    val all = favs.flatMap { departures(it, boards, now) }
    return all.firstOrNull { it.catch.dep.remindedBy(reminder) }
        ?: all.filter { it.walkKnown && it.leaveAt - now < 60 * 60 }.minByOrNull { it.leaveAt }
}
