package app.ontime.rules

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.roundToLong

/**
 * Leave reminder for a single trip.
 *
 * Fires [leadS] seconds before the leave time, which is the departure minus the walk, or minus [NO_WALK_LEAD_S] if
 * the walk is unknown. The alarm is set [ROUND_S] earlier to coincide with the rounded countdown reaching "now".
 *
 * The time follows the live departure with every sync. As syncs are rare while the screen is off, the departure is
 * also checked 10 and 4 minutes before and when the reminder fires.
 */
@Serializable
data class Leave(
    val type: Kind,
    val sn: String,
    val head: String,
    val stopName: String,
    val trip: String,
    /** Departure in epoch seconds, live if available. */
    val t: Long,
    /** Walk in seconds; 0 if unknown. */
    val walkS: Long,
    /** Lead time in seconds, taken from the setting. */
    val leadS: Long = 0,
    /** Id of the boarding stop. */
    val stopId: String = "",
    /** Whether the walk is part of a planned route; it then does not follow the walk to the stop set on a card. */
    val route: Boolean = false,
) {
    val line get() = LineId(type, sn)
    /** Nominal time of the reminder. */
    val ringAt get() = t - (if (walkS > 0) walkS else NO_WALK_LEAD_S) - leadS
    /** Minutes until the leave time, limited to the lead time. */
    fun minutesLeft(now: Long) = minOf(leadS / 60, maxOf(0L, ((ringAt + leadS - now) / 60.0).roundToLong())).toInt()
    /** Time of the alarm. */
    val fireAt get() = ringAt - ROUND_S
}

private val json = Json { ignoreUnknownKeys = true }

/** Writes a reminder as text, for intents and widgets. */
fun Leave.toText(): String = json.encodeToString(Leave.serializer(), this)
/** Reads a reminder; null if invalid. */
fun leaveOf(text: String?): Leave? = text?.let { runCatching { json.decodeFromString(Leave.serializer(), it) }.getOrNull() }

private const val NO_WALK_LEAD_S = 120L
private const val ROUND_S = 30L

/** Returns the next time to check the departure before [fireAt], or null if none remains. */
fun nextCheck(fireAt: Long, now: Long, before: List<Long>): Long? =
    before.map { fireAt - it }.filter { it > now + 5 }.minOrNull()

/**
 * Returns [l] updated from a new response for its stop and from [walk], if known. Null if the trip was cancelled;
 * unchanged if the response does not contain it.
 */
fun followed(l: Leave, at: StopDepartures, walk: Walk?): Leave? {
    if (l.trip.isEmpty()) return l
    if (l.trip in at.canceled) return null
    val dep = at.deps.firstOrNull { it.tripId == l.trip } ?: return l
    return l.copy(t = dep.t, walkS = if (walk == null || l.route) l.walkS else if (walk.atStop) 0 else maxOf(0, walk.s ?: 0))
}
