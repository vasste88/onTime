package app.ontime.rules

// Data returned by the BKK API

/** An upcoming departure at a stop. */
data class RawDep(
    val line: LineId, val head: String, val t: Long, val live: Boolean, val delay: Long,
    val routeId: String = "",
    val tripId: String = "",
    /** Ids of the alerts attached to this departure. */
    val alertIds: List<String> = emptyList(),
)

/** A stop of a line; [routes] are the ids of all lines stopping there. */
data class FoundStop(val id: String, val name: String, val routes: List<String>, val lat: Double?, val lon: Double?)

/** Departures at a stop, with data on the stop itself. */
class StopDepartures(
    val deps: List<RawDep>, val lat: Double?, val lon: Double?,
    /** Alerts by id. */
    val alerts: Map<String, Alert> = emptyMap(),
    /** Ids of cancelled trips. */
    val canceled: Set<String> = emptySet(),
    /** Ids of all lines stopping here. */
    val routes: List<String> = emptyList(),
)
