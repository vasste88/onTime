package app.ontime.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.CancellationException
import app.ontime.R
import app.ontime.bkk.Futar
import app.ontime.rules.Favorite
import app.ontime.rules.Line
import app.ontime.rules.LineId
import app.ontime.rules.Stop
import app.ontime.rules.linesAlong
import app.ontime.sync.errorText
import app.ontime.text.lineLabel

/** State of the line, stop and walk dialogs. Kept when the screen is rotated. */
class DialogModel : ViewModel() {
    /** Whether the line selection is open. */
    var picking by mutableStateOf(false)
    /** The stop selection, if open. */
    var stops by mutableStateOf<StopChoice?>(null)
    /** Id of the card being edited; null when adding cards. */
    var card by mutableStateOf<String?>(null)
    var walkFor by mutableStateOf<Stop?>(null)

    /** Opens the stop selection for [line], on [card] or for new cards if null. */
    fun chooseStops(line: Line, card: Favorite?) {
        stops = StopChoice(line, card)
    }

    fun close() {
        picking = false
        stops = null
        card = null
    }
}

/** Selection of the stops of [line]: those on [card], or for new cards if null. */
class StopChoice(val line: Line, val card: Favorite?) {
    private val before = card?.lines?.firstOrNull { it.id == line.id }?.at.orEmpty()
    /** Ticked stops and additional lines, by direction. */
    var ticked by mutableStateOf<Map<String, Set<String>>>(emptyMap())
        private set
    var others by mutableStateOf<Map<String, Set<LineId>>>(emptyMap())
    /** Text of the search field. */
    var find by mutableStateOf("")
    /** Directions of the line; null until loaded. */
    var dirs by mutableStateOf<List<Futar.Direction>?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** Requests the stops, unless already loaded. */
    suspend fun load(c: Context, key: String) {
        if (dirs != null) return
        error = null
        if (key.isBlank()) {
            error = c.getString(R.string.stop_needs_key)
            return
        }
        try {
            val all = Futar.lineStops(key, line)
            // An existing line is limited to its direction
            val mine = all.filter { d -> d.stops.any { it.id in before } }
            ticked = mine.associate { d -> d.head to d.stops.map { it.id }.filter { it in before }.toSet() }
            dirs = mine.ifEmpty { all }
            if (all.isEmpty()) error = c.getString(R.string.stop_list_empty, lineLabel(c, line.id))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = errorText(c, e)
        }
    }

    fun tick(d: Futar.Direction, ids: Set<String>) {
        // On a card, ticking the opposite direction clears the selection
        ticked = (if (card != null && before.isEmpty()) emptyMap() else ticked) + (d.head to ids)
    }

    /** The ticked stops of a direction. */
    fun stopsIn(d: Futar.Direction): List<Stop> = d.stops.filter { it.id in ticked[d.head].orEmpty() }
        .map { Stop(it.id, it.name, "→ " + d.head, it.lat, it.lon, routes = it.routes) }

    /** All ticked stops. */
    fun stops(): List<Stop> = dirs.orEmpty().flatMap { stopsIn(it) }

    /** One new card per direction with ticked stops. */
    fun newCards(): List<Favorite> = dirs.orEmpty().map { it to stopsIn(it) }.filter { it.second.isNotEmpty() }.map { (d, stops) ->
        val more = linesAlong(stops).filter { it.id != line.id && it.id in others[d.head].orEmpty() }
        Favorite(stops = stops, lines = listOf(line.copy(at = stops.map { it.id })) + more)
    }
}
