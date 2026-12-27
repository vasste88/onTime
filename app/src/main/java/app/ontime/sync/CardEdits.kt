package app.ontime.sync

import android.content.Context
import app.ontime.data.store
import app.ontime.home.Shortcuts
import app.ontime.rules.Favorite
import app.ontime.rules.Line
import app.ontime.rules.Stop
import app.ontime.rules.withNew

/** Changes to the cards. Each change is saved and followed by a sync. */
object CardEdits {
    private fun edit(c: Context, change: (List<Favorite>) -> List<Favorite>) {
        c.store.changeCards(change)
        Shortcuts.update(c)
        Sched.now(c)
    }

    /** Adds cards, one per selected direction. */
    fun add(c: Context, new: List<Favorite>) = edit(c) { withNew(it, new) }

    /** Sets the stops of [line] on card [id]; none removes the line, and the card with its last line. */
    fun setLine(c: Context, id: String, line: Line, stops: List<Stop>) = edit(c) { l ->
        l.map { if (it.id == id) it.withLine(line, stops) else it }.filter { it.lines.isNotEmpty() }
    }

    fun remove(c: Context, id: String) = edit(c) { l -> l.filter { it.id != id } }

    /** Reorders the cards. */
    fun reorder(c: Context, ids: List<String>) = edit(c) { l -> l.sortedBy { ids.indexOf(it.id) } }

    /** Sets the walk to a stop on all cards containing it; null uses the estimate. */
    fun setWalk(c: Context, stopId: String, min: Int?) = edit(c) { l ->
        l.map { f -> f.copy(stops = f.stops.map { if (it.id == stopId) it.copy(walkMin = min) else it }) }
    }
}
