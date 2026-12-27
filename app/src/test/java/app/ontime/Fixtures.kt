package app.ontime

import app.ontime.rules.Alert
import app.ontime.rules.Board
import app.ontime.rules.Boarding
import app.ontime.rules.Dep
import app.ontime.rules.Favorite
import app.ontime.rules.Kind
import app.ontime.rules.Line
import app.ontime.rules.LineId
import app.ontime.rules.Stop
import app.ontime.rules.board
import app.ontime.rules.cardView

/** Reference time in epoch seconds. */
const val NOW = 1_800_000_000L

val STOP_A = Stop("A", "Blaha Lujza tér", lat = 47.5000, lon = 19.1000)
/** About 1 km north of [STOP_A]. */
val STOP_B = Stop("B", "Keleti pályaudvar", lat = 47.5090, lon = 19.1000)
val TRAM_4 = LineId(Kind.TRAM, "4")
val TRAM_6 = LineId(Kind.TRAM, "6")
val FOUR = Line(TRAM_4, "BKK_3040")
val SIX = Line(TRAM_6, "BKK_3060")
/** Creates a card with [lines] at a single stop. */
fun card(s: Stop, vararg lines: Line) = Favorite(s.id, listOf(s), lines.map { it.copy(at = listOf(s.id)) })
val FAV = card(STOP_A, FOUR)

/** Creates a departure [min] minutes after [NOW]. */
fun dep(min: Int, trip: String = "t$min", sn: String = "4", head: String = "Jászai Mari tér") = Dep(NOW + min * 60, true, 0, trip, Kind.TRAM, sn, head, "A")

fun board(vararg mins: Int, walkMin: Int? = null, updated: Long = NOW, error: String? = null, atStop: Boolean = false) =
    Board(updated, mins.map { dep(it) }, error = error, from = listOf(Boarding("A", "Blaha Lujza tér", listOf(TRAM_4), walkMin?.let { it * 60L }, atStop = atStop)))

fun alert(id: String, start: Long = NOW - 60, end: Long? = null) = Alert(id, id, id, "", "", "", start, end)

/** Creates the presentation model of [FAV] with the given board. */
fun view(b: Board?, now: Long = NOW) = cardView(FAV, b, now)
