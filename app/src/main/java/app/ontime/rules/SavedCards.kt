package app.ontime.rules

import kotlinx.serialization.Serializable

// Stored form of the cards: the user's selection and, separately, BKK data on stops and lines

/** A stop selected by the user. [dir] is the destination displayed when it was added. */
@Serializable
data class SavedStop(val id: String, val name: String, val dir: String = "", val walkMin: Int? = null)

/** A line selected by the user; [at] are the ids of its boarding stops. */
@Serializable
data class SavedLine(val type: Kind, val sn: String, val routeId: String = "", val at: List<String>)

@Serializable
data class SavedCard(val id: String, val stops: List<SavedStop>, val lines: List<SavedLine>)

/** BKK data on a stop. [routes] are the ids of all lines stopping there. */
@Serializable
data class StopFacts(val lat: Double? = null, val lon: Double? = null, val routes: List<String> = emptyList())

/** BKK data on the stops and lines of the cards; [paths] by line. */
@Serializable
data class Facts(val stops: Map<String, StopFacts> = emptyMap(), val paths: Map<LineId, Path> = emptyMap()) {
    /** Adds the data carried by [new] stops where none is stored yet. */
    fun withStops(new: List<Stop>) = copy(stops = stops + new.associate { s ->
        val was = stops[s.id] ?: StopFacts()
        s.id to StopFacts(was.lat ?: s.lat, was.lon ?: s.lon, was.routes.ifEmpty { s.routes })
    })
}
