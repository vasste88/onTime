package app.ontime.data

import android.content.SharedPreferences
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import app.ontime.rules.AlertCache
import app.ontime.rules.Board
import app.ontime.rules.Facts
import app.ontime.rules.SyncStatus
import app.ontime.rules.Vehicle

/**
 * The results of the latest syncs: departures, alerts, stop and route data, and the sync status.
 *
 * All of it can be restored by another sync.
 */
class Known internal constructor(private val p: SharedPreferences, private val changed: () -> Unit) {
    private fun save(change: SharedPreferences.Editor.() -> Unit) = p.save(changed, change)

    private val savedFacts = Saved("facts", Facts.serializer(), Facts())
    val facts: Facts get() = savedFacts.get(p)
    /** Updates the stop and route data; calls are serialized. */
    @Synchronized fun learn(change: (Facts) -> Facts) {
        val was = facts
        change(was).let { if (it != was) save { savedFacts.put(this, it) } }
    }

    private val savedBoards = Saved("boards", MapSerializer(String.serializer(), Board.serializer()), emptyMap())
    /** Departures by card id. */
    var boards: Map<String, Board>
        get() = savedBoards.get(p)
        set(v) = save { savedBoards.put(this, v) }

    private val savedAlerts = Saved("alerts", AlertCache.serializer(), AlertCache(0, emptyMap()))
    /** Alerts by route, with the time of the request. */
    var alerts: AlertCache
        get() = savedAlerts.get(p)
        set(v) = save { savedAlerts.put(this, v) }

    /**
     * Vehicles approaching the stops shown in large widgets, by trip. Not persisted, as positions are only valid for
     * a short time.
     */
    @Volatile var vehicles: Map<String, Vehicle> = emptyMap()

    /** Id of the card nearest to the last known position. */
    var nearest: String?
        get() = p.getString("nearest", null)
        set(v) = save { putString("nearest", v) }

    /** Start of the last sync in epoch seconds; prevents overlapping requests from the tick. */
    var fetchedAt: Long
        get() = p.getLong("fetched", 0)
        set(v) = p.edit().putLong("fetched", v).apply()

    /** Time of the last tick of the widgets in epoch milliseconds. */
    var tickedAt: Long
        get() = p.getLong("ticked", 0)
        set(v) = p.edit().putLong("ticked", v).apply()

    /** Whether a requested sync is running. Not persisted, as a sync does not survive the process. */
    @Volatile var busy = false
        set(v) {
            field = v
            changed()
        }

    /** Result of the last sync. */
    val sync get() = SyncStatus(okAt = p.getLong("syncOk", 0), failedAt = p.getLong("syncFail", 0), error = p.getString("syncErr", null), busy = busy)
    fun syncOk(t: Long) {
        busy = false
        save { putLong("syncOk", t).remove("syncErr") }
    }
    fun syncFailed(t: Long, err: String) {
        busy = false
        save { putLong("syncFail", t).putString("syncErr", err) }
    }
}
