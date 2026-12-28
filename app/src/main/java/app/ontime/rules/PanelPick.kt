package app.ontime.rules

// Selects what the panel on top of a screen shows: what the user selected, otherwise what has the reminder, otherwise
// the first to leave for or to arrive

/** A departure to leave for. If the walk is unknown, [leaveAt] is the time of the departure itself. */
data class NextLeave(val fav: Favorite, val catch: Catch, val leaveAt: Long) {
    val walkKnown get() = catch.leaveAt != null
}

/** The departures of a card that can still be reached, without sample times. */
private fun departures(f: Favorite, boards: Map<String, Board>, now: Long): List<NextLeave> =
    boards[f.id]?.takeIf { !it.sample }?.let { catchable(it, now) }.orEmpty().map { NextLeave(f, it, it.leaveAt ?: it.dep.t) }

/**
 * Returns the departure for the panel of the main screen. Of the selected card [chosen] it is the one with the
 * [reminder] or the next one. If the card has none, it is the one with the reminder, or the first to leave for within
 * the next hour, among all cards.
 */
fun panelLeave(favs: List<Favorite>, boards: Map<String, Board>, now: Long, chosen: String? = null, reminder: Leave? = null): NextLeave? {
    val all = favs.flatMap { departures(it, boards, now) }
    val own = all.filter { it.fav.id == chosen }
    fun List<NextLeave>.reminded() = firstOrNull { it.catch.dep.remindedBy(reminder) }
    return own.reminded() ?: own.firstOrNull() ?: all.reminded()
        ?: all.filter { it.walkKnown && it.leaveAt - now < 60 * 60 }.minByOrNull { it.leaveAt }
}

/** Identifies a route by its trips, so that a selected one is found again after planning anew. */
val Journey.id get() = rides.joinToString("|") { it.trip.ifEmpty { "${it.line} ${it.start}" } }

/** Returns the route for the panel of the route screen: [chosen] by its id, the one with the [reminder], or the first. */
fun List<Journey>.panelRoute(chosen: String?, reminder: Leave?): Journey? =
    firstOrNull { it.id == chosen } ?: firstOrNull { it.remindedBy(reminder) } ?: firstOrNull()

/** The selection after a reminder of [id] was set or cancelled ([on]): a new one is shown instead of another selection. */
fun chosenAfterReminder(chosen: String?, id: String, on: Boolean): String? = if (on && chosen != id) null else chosen
