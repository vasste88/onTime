package app.ontime.rules

private const val FORGET_S = 7 * 24 * 3600L

/**
 * Returns the [active] alerts not yet in [seen], and the updated map of alert id to last occurrence.
 *
 * Alerts are kept for a week after their last occurrence, as those attached to departures disappear overnight.
 */
fun unseenAlerts(active: Set<String>, seen: Map<String, Long>, now: Long): Pair<List<String>, Map<String, Long>> =
    active.filter { it !in seen } to seen.filterValues { now - it < FORGET_S } + active.associateWith { now }
