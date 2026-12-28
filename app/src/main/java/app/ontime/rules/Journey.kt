package app.ontime.rules

import kotlinx.serialization.Serializable

/** A destination chosen by the user. [HOME] has no [name] and [icon] of its own, as its name is localized. */
@Serializable
data class Place(val id: String, val address: String, val lat: Double, val lon: Double, val name: String = "", val icon: String = "") {
    companion object {
        const val HOME = "home"
    }
}

/** Adds a place, or replaces the one with the same id in its position. */
fun List<Place>.with(p: Place): List<Place> = if (any { it.id == p.id }) map { if (it.id == p.id) p else it } else this + p

/** The places by id, starting with the home, which is null until it has an address. */
fun List<Place>.withHome(): List<Pair<String, Place?>> =
    listOf(Place.HOME to firstOrNull { it.id == Place.HOME }) + filter { it.id != Place.HOME }.map { it.id to it }

/** Returns an unused id for a new place. */
fun List<Place>.newId(): String = "p" + ((mapNotNull { it.id.removePrefix("p").toIntOrNull() }.maxOrNull() ?: 0) + 1)

/** Part of a journey: a walk, or a ride on [line], with the [stops] passed on the way. Times are in epoch seconds. */
data class Step(
    val line: LineId?, val start: Long, val end: Long,
    val head: String = "", val from: String = "", val to: String = "", val live: Boolean = false,
    val metres: Int = 0, val stops: List<String> = emptyList(),
    val trip: String = "", val fromId: String = "",
) {
    val walk get() = line == null
    val seconds get() = end - start
}

/** A way to a destination. */
data class Journey(val steps: List<Step>) {
    val leave get() = steps.first().start
    val arrive get() = steps.last().end
    val rides get() = steps.filter { !it.walk }

    /** The points between the steps, from the start to the destination. */
    val points: List<Point> get() = steps.mapIndexed { i, s ->
        val name = if (s.walk) steps.getOrNull(i - 1)?.to else s.from
        Point(s.start, name, steps.getOrNull(i - 1), s, maxOf(0L, (steps.getOrNull(i + 1)?.start ?: s.end) - s.end))
    } + Point(arrive, null, steps.last(), null)
}

/** Creates the reminder to leave for the first ride; null without a ride that can be followed. */
fun leaveFor(j: Journey, leadS: Long): Leave? {
    val s = j.rides.firstOrNull() ?: return null
    val line = s.line ?: return null
    if (s.trip.isEmpty() || s.fromId.isEmpty()) return null
    return Leave(line.kind, line.sn, s.head, s.from, s.trip, s.start, s.start - j.leave, leadS, s.fromId, route = true)
}

/** Whether the reminder [l] is for this journey. */
fun Journey.remindedBy(l: Leave?) = l != null && l.trip.isNotEmpty() && rides.firstOrNull()?.trip == l.trip

/**
 * A point of a journey where a step begins or the journey ends.
 *
 * [name] is null at the start of a walk from the current position and at the destination. [wait] is the time in
 * seconds between [next] and the step after it.
 */
data class Point(val at: Long, val name: String?, val before: Step?, val next: Step?, val wait: Long = 0)

/** Creates a journey, joining consecutive walks (BKK reports stairs and platforms separately); null without steps. */
fun journeyOf(steps: List<Step>): Journey? {
    val joined = steps.fold(emptyList<Step>()) { l, s ->
        val last = l.lastOrNull()
        if (last != null && last.walk && s.walk) l.dropLast(1) + last.copy(end = s.end, to = s.to, metres = last.metres + s.metres) else l + s
    }
    return if (joined.isEmpty()) null else Journey(joined)
}

/** Journeys that can still be caught, the earliest arrival first; of equal ones, the one that leaves later. */
fun List<Journey>.inOrder(now: Long): List<Journey> =
    filter { it.leave > now - 60 }.distinct().sortedWith(compareBy<Journey> { it.arrive }.thenByDescending { it.leave })
