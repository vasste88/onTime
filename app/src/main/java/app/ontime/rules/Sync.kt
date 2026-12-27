package app.ontime.rules

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

// A sync in three steps: [planSync], [fetch] and [applySync]. Planning and applying are free of side effects;
// [Syncer] provides the input and stores the result.

/** Requests made to BKK. */
interface Bkk {
    /** Returns the departures from a stop; [quick] uses short timeouts. */
    suspend fun departuresAt(stopId: String, quick: Boolean = false): StopDepartures
    /** Returns the complete routes of a line. */
    suspend fun linePaths(line: Line): List<List<Pass>>
    /** Returns alerts by route id. */
    suspend fun routeAlerts(routes: Set<String>): Map<String, List<Alert>>
    /** Returns the vehicle of a trip; null if BKK does not report its position. */
    suspend fun vehicle(trip: String): Vehicle?
}

/** Input of a sync. [reminderStop] is the stop of the active reminder; [force] includes cards that are not due. */
data class SyncStart(
    val favs: List<Favorite>,
    val boards: Map<String, Board>,
    val alerts: AlertCache,
    val here: Pos?,
    val nearest: String?,
    val reminderStop: String?,
    val force: Boolean,
    val now: Long,
)

/** Requests to make. [from] are the boarding stops by card, [due] the cards to update. */
data class Questions(
    val from: Map<String, List<Boarding>>,
    val due: List<String>,
    val stops: List<String>,
    /** Lines whose route is unknown or outdated. */
    val lines: List<Line>,
    /** Routes to request alerts for; empty if the stored alerts are recent. */
    val routes: Set<String>,
)

class Answers(
    val stops: Map<String, Result<StopDepartures>>,
    val paths: Map<LineId, Result<List<List<Pass>>>> = emptyMap(),
    val alerts: Result<Map<String, List<Alert>>>? = null,
)

/** Output of a sync. [failure] describes a failed request; [asked] tells whether any card was due. */
data class SyncResult(
    val boards: Map<String, Board>, val alerts: AlertCache, val nearest: String?, val failure: String?, val asked: Boolean,
)

private const val ALERTS_EVERY_S = 5 * 60L

fun planSync(s: SyncStart): Questions {
    val from = s.favs.associate { it.id to boardings(it, s.here, s.boards[it.id]?.from.orEmpty()) }
    // Due by time, or because the boarding stop of a line changed
    fun stops(l: List<Boarding>) = l.associate { it.id to it.lines.toSet() }
    val due = s.favs.map { it.id }.filter { id ->
        s.force || SyncPlan.due(s.boards[id], s.now) || stops(from.getValue(id)) != stops(s.boards[id]?.from.orEmpty())
    }
    // One request per displayed stop, plus the reminder's stop if not displayed
    val shown = from.values.flatten().map { it.id }
    val reminder = s.reminderStop?.takeIf { it.isNotEmpty() && it !in shown }
    val lines = s.favs.flatMap { it.lines }
    val routes = lines.map { it.route }.filter { it.isNotEmpty() }.toSet()
    return Questions(
        from, due,
        stops = (due.flatMap { id -> from.getValue(id).map { it.id } } + listOfNotNull(reminder)).distinct(),
        lines = lines.filter { it.path?.old(s.now) != false }.distinctBy { it.id },
        // Every 5 minutes, or when a line was added
        routes = if (s.now - s.alerts.at < ALERTS_EVERY_S && s.alerts.byRoute.keys.containsAll(routes)) emptySet() else routes,
    )
}

/** Whether a request failed because the phone has no connection. */
fun offline(e: Throwable) = e is java.net.UnknownHostException || e is java.net.ConnectException

/** Limits concurrent requests. */
private val gate = Semaphore(4)

/** Wraps the result of a request; cancellation is propagated. */
suspend fun <T> ask(call: suspend () -> T): Result<T> = gate.withPermit {
    try {
        Result.success(call())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun fetch(q: Questions, bkk: Bkk): Answers = coroutineScope {
    val paths = q.lines.map { l -> async { l.id to ask { bkk.linePaths(l) } } }
    val alerts = if (q.routes.isEmpty()) null else async { ask { bkk.routeAlerts(q.routes) } }
    val stops = q.stops.map { id -> async { id to ask { bkk.departuresAt(id) } } }
    Answers(stops.awaitAll().toMap(), paths.awaitAll().toMap(), alerts?.await())
}

/** Applies the responses. [reason] converts an error to a message. */
fun applySync(s: SyncStart, q: Questions, a: Answers, reason: (Throwable) -> String): SyncResult {
    // Keeps the stored alerts if the request failed
    val alerts = a.alerts?.getOrNull()?.let { got -> AlertCache(s.now, q.routes.associateWith { got[it].orEmpty() }) } ?: s.alerts
    var failure: String? = null
    val boards = s.favs.associate { f ->
        val was = s.boards[f.id]?.takeIf { !it.sample } ?: Board(s.now, emptyList())
        val from = q.from.getValue(f.id)
        val b = if (from.all { it.id in a.stops }) board(f, from, a.stops, was, s.now) { e -> reason(e).also { failure = it } } else was.copy(from = from)
        // Alerts attached to departures and those of the lines themselves, which also exist without service
        val onLines = f.lines.flatMap { l -> alerts.byRoute[l.route].orEmpty().map { it.copy(lines = listOf(l.id)) } }
        f.id to b.copy(alerts = merged(b.alerts + onLines).filter { it.activeAt(s.now) })
    }
    return SyncResult(boards, alerts, nearestFavorite(s.favs, s.here, s.nearest) ?: s.nearest, failure, asked = s.force || q.due.isNotEmpty())
}

/**
 * Creates the board of a card from the responses for its stops.
 *
 * All departures are kept, as the first ones may be out of reach on foot. Stops without a response keep their
 * previous departures, and the board carries the error.
 */
fun board(
    f: Favorite, from: List<Boarding>, answers: Map<String, Result<StopDepartures>>, was: Board, now: Long, reason: (Throwable) -> String,
): Board {
    var error: String? = null
    var reached = false // BKK, by a request that failed
    val alerts = mutableListOf<Alert>()
    val deps = from.flatMap { b ->
        val got = answers.getValue(b.id)
        got.exceptionOrNull()?.let {
            error = reason(it)
            if (!offline(it)) reached = true
            return@flatMap was.deps.filter { d -> d.stop == b.id }
        }
        val at = got.getOrThrow()
        val lines = f.lines.filter { it.id in b.lines }
        val mine = at.deps.filter { d -> lines.any { it.runs(d.routeId, d.line) } }
        alerts += mine.flatMap { d ->
            (d.alertIds.mapNotNull { at.alerts[it] } + at.alerts.values.filter { d.routeId in it.routeIds })
                .map { it.copy(lines = listOf(d.line)) }
        }
        // Removes suffixes such as "[Fényvillamos]" from the destination
        mine.map { Dep(it.t, it.live, it.delay, it.tripId, it.line.kind, it.line.sn, it.head.replace(BRACKET_TAIL, ""), b.id) }
    }.sortedBy { it.t }
    return if (error == null) Board(now, deps, from = from, alerts = merged(alerts))
    else was.copy(
        deps = deps, error = error, from = from, alerts = merged(was.alerts + alerts),
        fails = if (reached) was.fails + 1 else 0, tried = now,
    )
}

/** Merges duplicate alerts and combines their lines. */
private fun merged(l: List<Alert>): List<Alert> =
    l.groupBy { it.id }.values.map { g -> g.last().copy(lines = g.flatMap { it.lines }.distinct()) }

private val BRACKET_TAIL = Regex("""\s*\[[^\]]*\]\s*$""")

/** Updates [known] from the responses, limited to stops and lines on [favs]. */
fun learned(known: Facts, favs: List<Favorite>, a: Answers, now: Long): Facts {
    val lines = favs.flatMap { it.lines }.groupBy { it.id }
    return Facts(
        favs.flatMap { it.stops }.map { it.id }.distinct().associateWith { id ->
            val was = known.stops[id] ?: StopFacts()
            val at = a.stops[id]?.getOrNull() ?: return@associateWith was
            StopFacts(was.lat ?: at.lat, was.lon ?: at.lon, at.routes.ifEmpty { was.routes })
        },
        lines.mapNotNull { (id, on) ->
            val got = a.paths[id]?.getOrNull()?.let { Path.of(it, on.flatMap { l -> l.at }.distinct(), now) }
            (got ?: known.paths[id])?.let { id to it }
        }.toMap(),
    )
}
