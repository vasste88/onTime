package app.ontime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import app.ontime.rules.AlertFilter
import app.ontime.rules.Board
import app.ontime.rules.Catch
import app.ontime.rules.Boarding
import app.ontime.rules.Empty
import app.ontime.rules.Favorite
import app.ontime.rules.Fresh
import app.ontime.rules.Kind
import app.ontime.rules.LineId
import app.ontime.rules.Near
import app.ontime.rules.OldPosition
import app.ontime.rules.Stale
import app.ontime.rules.accessibility
import app.ontime.rules.board
import app.ontime.rules.cardView
import app.ontime.rules.freshness
import app.ontime.rules.leaveFor
import app.ontime.rules.panelLeave
import app.ontime.rules.wording

class CardViewTest {
    private fun shown(b: Board?, now: Long = NOW) =
        view(b, now).next.map { ((it.dep.t - NOW) / 60).toInt() }

    @Test fun `departures you cannot walk to in time are dropped`() {
        assertEquals(listOf(5, 12), shown(board(2, 5, 12, walkMin = 4)))
        assertEquals(NOW + 60, view(board(2, 5, 12, walkMin = 4), NOW).next.first().leaveAt)
    }

    @Test fun `leaving up to 30 seconds late still counts`() {
        assertEquals(listOf(4), shown(board(4, walkMin = 4), NOW + 29))
        assertEquals(emptyList<Int>(), shown(board(4, walkMin = 4), NOW + 30))
    }

    @Test fun `at the stop or without a walk time every departure counts`() {
        assertEquals(listOf(2, 5), shown(board(2, 5, walkMin = 4, atStop = true)))
        assertEquals(listOf(2, 5), shown(board(2, 5)))
        assertNull(view(board(2, 5), NOW).next.first().leaveAt)
    }

    @Test fun `says why there is nothing to show`() {
        fun why(b: Board?, now: Long = NOW) = view(b, now).empty
        assertEquals(Empty.LOADING, why(null))
        assertEquals(Empty.NO_DEPARTURES, why(board()))
        assertEquals(Empty.TOO_LATE, why(board(2, walkMin = 5)))
        assertEquals(Empty.NO_LIVE, why(board(error = "offline")))
        // All saved departures have left, e.g. while the screen was off
        assertEquals(Empty.LOADING, why(board(2, walkMin = 5), NOW + 600))
        assertNull(why(board(2)))
    }

    @Test fun `the dot follows how often the line is synced`() {
        val near = board(5)
        assertEquals(Fresh.GOOD, freshness(near, NOW + 60))
        assertEquals(Fresh.AGING, freshness(near, NOW + 61))
        assertEquals(Fresh.OLD, freshness(near, NOW + 121))
        // Departures far ahead are updated every 2 minutes, so the times become outdated later
        assertEquals(Fresh.GOOD, freshness(board(40), NOW + 145))
        assertEquals(Fresh.OLD, freshness(board(40), NOW + 300))
    }

    @Test fun `only alerts in force are shown`() {
        val b = board(5).copy(alerts = listOf(alert("now"), alert("over", end = NOW - 1), alert("later", start = NOW + 60)))
        assertEquals(listOf("now"), view(b, NOW).alerts.map { it.id })
    }

    @Test fun `the strip picks the soonest leave time, not the soonest departure`() {
        val b = card(STOP_B, SIX)
        val next = panelLeave(listOf(FAV, b), mapOf("A" to board(6, walkMin = 1), "B" to board(9, walkMin = 8)), NOW)
        assertEquals(b, next?.fav)
        assertNull(panelLeave(listOf(FAV), mapOf("A" to board(6)), NOW)) // no walk time
        assertNull(panelLeave(listOf(FAV), mapOf("A" to board(70, walkMin = 1)), NOW)) // over an hour away
    }

    @Test fun `a chosen card shows its next departure, also without a walk or far ahead`() {
        val b = card(STOP_B, SIX)
        val boards = mapOf("A" to board(6, 9, walkMin = 1), "B" to board(70))
        assertEquals(NOW + 5 * 60, panelLeave(listOf(FAV, b), boards, NOW, "A")?.leaveAt)
        val far = panelLeave(listOf(FAV, b), mapOf(b.id to board(70)), NOW, b.id)!!
        assertEquals(NOW + 70 * 60, far.leaveAt)
        assertFalse(far.walkKnown)
        // A card that was removed or has no departures leaves the panel to the others
        assertEquals(FAV, panelLeave(listOf(FAV, b), boards, NOW, "gone")?.fav)
        assertEquals(FAV, panelLeave(listOf(FAV, b), boards - "B", NOW, b.id)?.fav)
    }

    @Test fun `the departure with the reminder comes first`() {
        val b = card(STOP_B, SIX)
        val later = dep(20).copy(trip = "later", stop = "A")
        val boards = mapOf("A" to board(6, walkMin = 1).let { it.copy(deps = it.deps + later) }, "B" to board(9, walkMin = 8))
        val reminder = leaveFor(FAV, Catch(later, null), 0)
        assertEquals(b, panelLeave(listOf(FAV, b), boards, NOW)?.fav)
        assertEquals("later", panelLeave(listOf(FAV, b), boards, NOW, reminder = reminder)?.catch?.dep?.trip)
        assertEquals("later", panelLeave(listOf(FAV, b), boards, NOW, "A", reminder)?.catch?.dep?.trip)
        assertEquals(b, panelLeave(listOf(FAV, b), boards, NOW, b.id, reminder)?.fav)
    }

    @Test fun `a line matches by route id even with a new number`() {
        assertTrue(FOUR.runs("BKK_3040", LineId(Kind.TRAM, "4B")))
        assertTrue(FOUR.runs("BKK_9999", TRAM_4))
        assertFalse(FOUR.runs("BKK_3060", TRAM_6))
    }

    @Test fun `departures say which line they are only when they differ`() {
        assertFalse(view(board(2, 5), NOW).mixed)
        assertTrue(view(Board(NOW, listOf(dep(2), dep(5, sn = "6"))), NOW).mixed)
        assertTrue(view(Board(NOW, listOf(dep(2), dep(5, head = "Máshova"))), NOW).mixed)
        assertFalse(view(Board(NOW, listOf(dep(2), dep(3), dep(4), dep(5), dep(9, sn = "6"))), NOW).mixed) // only the first departures count
    }

    @Test fun `old times say so, sample times don't`() {
        assertNull(view(board(5), NOW + 60).stale)
        assertEquals(Stale(null, NOW), view(board(9), NOW + 200).stale)
        assertEquals(Stale("offline", NOW), view(board(5, error = "offline"), NOW).stale)
        assertNull(view(board(5).copy(sample = true), NOW + 900).stale)
    }

    @Test fun `says the nearest stop only where the stop can change`() {
        val whole = Favorite("w").withLine(FOUR, listOf(STOP_A, STOP_B))
        fun b(near: Boolean) = board(5).let { b -> b.copy(from = b.from.map { it.copy(near = near) }) }
        assertEquals(Near.NOT, cardView(FAV, b(false), NOW).near)
        assertEquals(Near.NEAREST, cardView(whole, b(true), NOW).near)
        assertEquals(Near.UNKNOWN, cardView(whole, b(false), NOW).near)
        assertEquals(Near.NO_LOCATION, cardView(whole, b(true), NOW, locationOn = false).near)
        assertEquals(Near.NEAREST, cardView(FAV, b(false), NOW, nearestCard = true).near) // a widget for the nearest card
        assertEquals("Blaha Lujza tér", cardView(whole, b(true), NOW).stopNow)
        assertNull(cardView(FAV, b(true), NOW).stopNow) // already part of the title
    }

    @Test fun `only the departure it was set for shows the reminder`() {
        val v = view(board(5, 9), NOW)
        val l = leaveFor(FAV, v.next[1], 0)
        assertEquals(listOf(false, true), cardView(FAV, board(5, 9), NOW, l).let { r -> r.next.map(r::reminded) })
    }

    @Test fun `each departure counts with the walk to its own stop`() {
        // Walk of 3 minutes to stop A and 8 minutes to stop B
        val b = Board(NOW, listOf(dep(2), dep(4), dep(5).copy(stop = "B"), dep(9).copy(stop = "B")), from = listOf(
            Boarding("A", "Blaha Lujza tér", listOf(TRAM_4), 180), Boarding("B", "Keleti pályaudvar", listOf(TRAM_6), 480),
        ))
        assertEquals(listOf(4, 9), shown(b))
        val l = leaveFor(FAV, view(b, NOW).next.last(), 0)
        assertEquals("B", l.stopId)
        assertEquals("Keleti pályaudvar", l.stopName)
        assertEquals(480, l.walkS)
    }

    @Test fun `a widget says when the position it follows is old`() {
        val whole = Favorite("w").withLine(FOUR, listOf(STOP_A, STOP_B))
        fun old(f: Favorite, minutesAgo: Int?, nearestCard: Boolean? = null, on: Boolean = true) =
            cardView(f, board(5), NOW, locationOn = on, nearestCard = nearestCard, positionAt = minutesAgo?.let { NOW - it * 60 }).oldPosition
        assertNull(old(whole, 4))
        assertEquals(OldPosition(12), old(whole, 12))
        assertEquals(OldPosition(29), old(whole, 29))
        assertEquals(OldPosition(null), old(whole, 30)) // too old to be used
        assertEquals(OldPosition(12), old(FAV, 12, nearestCard = true)) // a widget for the nearest card
        assertNull(old(FAV, 12)) // independent of the position
        assertNull(old(whole, null)) // updated by background syncs
        assertNull(old(whole, 12, on = false))
        assertNull(cardView(whole, board(5), NOW, positionAt = 0).oldPosition) // no position yet
    }

    @Test fun `an acknowledged alert stays away until BKK changes it`() {
        val a = alert("lift")
        val b = board(5).copy(alerts = listOf(a, alert("detour")))
        val f = AlertFilter(known = mapOf("lift" to a.wording))
        val v = cardView(FAV, b, NOW, filter = f)
        assertEquals(listOf("detour"), v.alerts.map { it.id })
        assertEquals(listOf("lift"), v.hiddenAlerts.map { it.id })
        assertFalse(f.hides(a.copy(textHu = "Már két megállónál")))
        assertTrue(f.hides(a.copy(lines = listOf(TRAM_6), end = NOW + 9))) // same wording
    }

    @Test fun `accessibility alerts can be hidden, all of them and nothing else`() {
        val lift = alert("x").copy(titleHu = "Pillangó utca állomás akadálymentesen nem érhető el", titleEn = "currently no barrier-free access is available to Pillangó utca station")
        assertTrue(lift.accessibility)
        val f = AlertFilter(hideAccessibility = true)
        assertTrue(f.hides(lift))
        assertFalse(f.hides(alert("x").copy(titleHu = "megállóáthelyezés", titleEn = "stop relocation")))
        assertFalse(AlertFilter().hides(lift))
    }
}
