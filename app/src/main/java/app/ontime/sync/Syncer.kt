package app.ontime.sync

import android.content.Context
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import app.ontime.bkk.Futar
import app.ontime.data.PerApp
import app.ontime.data.Store
import app.ontime.data.store
import app.ontime.notify.Reminders
import app.ontime.notify.reminders
import app.ontime.rules.Answers
import app.ontime.rules.Bkk
import app.ontime.rules.Board
import app.ontime.rules.Favorite
import app.ontime.rules.Line
import app.ontime.rules.Pos
import app.ontime.rules.SyncPlan
import app.ontime.rules.SyncResult
import app.ontime.rules.SyncStart
import app.ontime.rules.Vehicle
import app.ontime.rules.applySync
import app.ontime.rules.ask
import app.ontime.rules.catchable
import app.ontime.rules.fetch
import app.ontime.rules.followed
import app.ontime.rules.learned
import app.ontime.rules.nearestFavorite
import app.ontime.rules.planSync
import app.ontime.rules.sampleBoard
import app.ontime.rules.walkTo
import app.ontime.rules.wayDownS

/** What a sync needs from the phone. */
interface Phone {
    /** Returns the position, or null if location is off or the position is unknown. */
    suspend fun position(): Pos?
    /** Redraws the widgets. */
    suspend fun redraw()
    /** The cards in widgets that are large enough for the route strip. */
    fun stripCards(): List<Favorite>
    /** Notifies about new alerts. */
    fun announce(boards: Map<String, Board>)
    /** Describes an error to the user. */
    fun reason(e: Throwable): String
    /** Direction of a line whose stop does not name one, for sample times. */
    fun direction(line: Line): String
}

/** Runs syncs: collects the input, stores the result, and updates the reminder, alerts and widgets. */
class Syncer(
    private val store: Store, private val reminders: Reminders, private val phone: Phone, private val bkk: (key: String) -> Bkk,
    private val clock: () -> Long = { System.currentTimeMillis() / 1000 },
) {
    /** Serializes syncs. */
    private val lock = Mutex()

    /** Whether departures are due and no sync has just started. */
    fun due(): Boolean {
        val now = clock()
        return now - store.known.fetchedAt >= SyncPlan.NEAR_S && SyncPlan.anyDue(store.cards, store.known.boards, now)
    }

    /** Synchronizes the cards; [force] includes those that are not due. */
    suspend fun refresh(force: Boolean = true) = lock.withLock {
        val key = store.choices.key
        val known = store.known
        val favs = store.cards
        val now = clock()
        known.fetchedAt = now
        val here = if (favs.isNotEmpty()) phone.position() else null
        val start = SyncStart(favs, known.boards, known.alerts, here, known.nearest, reminders.current?.stopId, force, now)
        val q = planSync(start)
        if (key.isBlank()) {
            nearestFavorite(favs, here, start.nearest)?.let { known.nearest = it }
            known.boards = favs.associate { it.id to sampleBoard(it, q.from.getValue(it.id), now, phone::direction) }
            known.syncOk(now)
            phone.redraw()
            return@withLock
        }
        val api = bkk(key)
        val answers = fetch(q, api)
        // If replaced by a newer sync, nothing is stored. There is no suspension point from here on.
        currentCoroutineContext().ensureActive()
        keep(start, answers, applySync(start, q, answers, phone::reason))
        phone.redraw()
        // Requested last, so that the new times do not wait for them
        val v = vehicles(api, now)
        if (v != known.vehicles) {
            known.vehicles = v
            phone.redraw()
        }
    }

    /** Returns the vehicles for the route strips. After a failed request the last position is kept, until it is outdated. */
    private suspend fun vehicles(api: Bkk, now: Long): Map<String, Vehicle> = coroutineScope {
        val boards = store.known.boards
        phone.stripCards().mapNotNull { f -> boards[f.id]?.let { catchable(it, now) }?.firstOrNull()?.dep }
            .filter { followed(it, now) }.map { it.trip }.distinct()
            .map { t -> async { t to ask { api.vehicle(t) }.getOrElse { store.known.vehicles[t] } } }.awaitAll()
            .mapNotNull { (t, v) -> v?.let { t to it } }.toMap()
    }

    private fun keep(s: SyncStart, a: Answers, r: SyncResult) {
        val known = store.known
        known.boards = r.boards
        if (r.alerts != s.alerts) known.alerts = r.alerts
        if (r.nearest != null && r.nearest != s.nearest) known.nearest = r.nearest
        // Uses the current cards, which may have changed during the sync
        known.learn { learned(it, store.cards, a, s.now) }
        reminders.current?.let { l ->
            val stop = s.favs.flatMap { it.stops }.firstOrNull { it.id == l.stopId }
            a.stops[l.stopId]?.getOrNull()?.let { reminders.follow(it, stop?.let { st -> walkTo(st, s.here, wayDownS(l.line)) }) }
        }
        phone.announce(r.boards)
        if (r.failure != null) known.syncFailed(s.now, r.failure) else if (r.asked) known.syncOk(s.now) else known.busy = false
    }

    /** Updates the departure time of the active reminder. */
    suspend fun checkReminder() {
        val stopId = reminders.current?.stopId.orEmpty()
        val key = store.choices.key
        if (stopId.isEmpty() || key.isBlank()) return
        ask { bkk(key).departuresAt(stopId, quick = true) }.onSuccess { reminders.follow(it, null) }
    }
}

/** The app's syncer. */
val Context.syncer: Syncer by PerApp { c -> Syncer(c.store, c.reminders, ThisPhone(c), Futar::with) }
