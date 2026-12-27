package app.ontime

import java.io.IOException
import java.util.concurrent.ConcurrentLinkedQueue
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import app.ontime.rules.Alert
import app.ontime.rules.AlertCache
import app.ontime.rules.Answers
import app.ontime.rules.Bkk
import app.ontime.rules.Board
import app.ontime.rules.Facts
import app.ontime.rules.Favorite
import app.ontime.rules.Kind
import app.ontime.rules.Line
import app.ontime.rules.LineId
import app.ontime.rules.Pass
import app.ontime.rules.Path
import app.ontime.rules.Pos
import app.ontime.rules.RawDep
import app.ontime.rules.Stop
import app.ontime.rules.StopDepartures
import app.ontime.rules.StopFacts
import app.ontime.rules.SyncResult
import app.ontime.rules.SyncStart
import app.ontime.rules.applySync
import app.ontime.rules.fetch
import app.ontime.rules.joined
import app.ontime.rules.learned
import app.ontime.rules.planSync

/** Verifies complete syncs against a simulated BKK API. */
class WholeSyncTest {
    private class FakeBkk(
        var deps: Map<String, List<RawDep>> = emptyMap(),
        var down: Set<String> = emptySet(),
        var alerts: Map<String, List<Alert>>? = emptyMap(),
        var offline: Boolean = false,
    ) : Bkk {
        val asked = ConcurrentLinkedQueue<String>()
        override suspend fun vehicle(trip: String) = null
        override suspend fun departuresAt(stopId: String, quick: Boolean): StopDepartures {
            asked += stopId
            if (stopId in down) throw if (offline) java.net.UnknownHostException() else IOException("down")
            return StopDepartures(deps[stopId].orEmpty(), 47.5, 19.1, routes = listOf("BKK_3040"))
        }
        override suspend fun linePaths(line: Line): List<List<Pass>> {
            asked += "path " + line.id
            return listOf(listOf(Pass("A", "Blaha Lujza tér"), Pass("B", "Keleti pályaudvar"), Pass("Z", "Vége")))
        }
        override suspend fun routeAlerts(routes: Set<String>): Map<String, List<Alert>> {
            asked += "alerts"
            return alerts ?: throw IOException("down")
        }
    }

    private fun raw(min: Int, line: Line = FOUR, now: Long = NOW) = RawDep(line.id, "Jászai Mari tér", now + min * 60, true, 0, line.routeId, "${line.sn}-$min")
    private val whole = Favorite("whole").withLine(FOUR, listOf(STOP_A, STOP_B))
    private fun at(s: Stop) = Pos(s.lat!!, s.lon!!, 20f)

    private fun start(vararg f: Favorite, boards: Map<String, Board> = emptyMap(), here: Pos? = null, now: Long = NOW, force: Boolean = false, reminder: String? = null) =
        SyncStart(f.toList(), boards, AlertCache(0, emptyMap()), here, null, reminder, force, now)

    private fun sync(s: SyncStart, bkk: Bkk): Pair<SyncResult, List<Favorite>> = runBlocking {
        val q = planSync(s)
        val a = fetch(q, bkk)
        applySync(s, q, a) { "offline" } to joined(s.favs.map { it.saved() }, learned(Facts(), s.favs, a, s.now))
    }

    @Test fun `the first sync fills a new card and learns its stop and line`() {
        val bkk = FakeBkk(mapOf("A" to listOf(raw(9), raw(3), raw(5, SIX))))
        val (r, favs) = sync(start(FAV), bkk)
        assertEquals(listOf("4-3", "4-9"), r.boards.getValue("A").deps.map { it.trip })
        assertNull(r.failure)
        assertEquals(setOf("A", "alerts", "path TRAM:4"), bkk.asked.toSet())
        assertEquals(listOf("BKK_3040"), favs.single().stops.single().routes)
        assertEquals(listOf("Blaha Lujza tér", "Keleti pályaudvar"), favs.single().lines.single().path?.around("A", 2)?.names)
    }

    @Test fun `nothing is asked again before it is due`() {
        val bkk = FakeBkk(mapOf("A" to listOf(raw(25))))
        val (first, favs) = sync(start(FAV), bkk)
        bkk.asked.clear()
        val s = start(favs.single(), boards = first.boards, now = NOW + 60).copy(alerts = first.alerts)
        val (second, _) = sync(s, bkk)
        assertTrue(bkk.asked.isEmpty())
        assertEquals(first.boards, second.boards)
        assertEquals(false, second.asked)
        sync(s.copy(force = true), bkk)
        assertEquals(listOf("A"), bkk.asked.toList()) // forced
    }

    @Test fun `offline keeps the last times and says why, then recovers`() {
        val bkk = FakeBkk(mapOf("A" to listOf(raw(3), raw(9))))
        val (first, _) = sync(start(FAV), bkk)
        bkk.down = setOf("A")
        val (off, _) = sync(start(FAV, boards = first.boards, now = NOW + 60), bkk)
        assertEquals("offline", off.failure)
        assertEquals(first.boards.getValue("A").deps, off.boards.getValue("A").deps)
        assertEquals(NOW, off.boards.getValue("A").updated)
        bkk.down = emptySet()
        val (on, _) = sync(start(FAV, boards = off.boards, now = NOW + 90), bkk)
        assertNull(on.boards.getValue("A").error)
        assertEquals(NOW + 90, on.boards.getValue("A").updated)
    }

    @Test fun `failures of BKK are counted, a missing connection is not`() {
        val bkk = FakeBkk(mapOf("A" to listOf(raw(3))), down = setOf("A"))
        val (one, _) = sync(start(FAV), bkk)
        val (two, _) = sync(start(FAV, boards = one.boards, now = NOW + 30), bkk)
        assertEquals(2 to NOW + 30, two.boards.getValue("A").let { it.fails to it.tried })
        bkk.offline = true
        val (off, _) = sync(start(FAV, boards = two.boards, now = NOW + 90), bkk)
        assertEquals(0, off.boards.getValue("A").fails)
        bkk.down = emptySet()
        assertEquals(0, sync(start(FAV, boards = two.boards, now = NOW + 90), bkk).first.boards.getValue("A").fails)
    }

    @Test fun `one stop failing leaves the other cards alone`() {
        val b = card(STOP_B, FOUR)
        val bkk = FakeBkk(mapOf("A" to listOf(raw(3)), "B" to listOf(raw(7))), down = setOf("A"))
        val (r, _) = sync(start(FAV, b), bkk)
        assertEquals("offline", r.boards.getValue("A").error)
        assertNull(r.boards.getValue("B").error)
        assertEquals(listOf("4-7"), r.boards.getValue("B").deps.map { it.trip })
    }

    @Test fun `walking on to the next stop asks about that one at once, and only that one`() {
        val bkk = FakeBkk(mapOf("A" to listOf(raw(25)), "B" to listOf(raw(28))))
        val (first, _) = sync(start(whole, here = at(STOP_A)), bkk)
        assertEquals("A", first.boards.getValue("whole").from.single().id)
        bkk.asked.clear()
        val (second, _) = sync(start(whole, boards = first.boards, here = at(STOP_B), now = NOW + 30), bkk)
        assertEquals("B", second.boards.getValue("whole").from.single().id)
        assertEquals(listOf("4-28"), second.boards.getValue("whole").deps.map { it.trip })
        assertTrue("B" in bkk.asked && "A" !in bkk.asked)
    }

    @Test fun `a stop two cards share is asked about once`() {
        val bkk = FakeBkk()
        sync(start(FAV, whole.copy(id = "A#2")), bkk)
        assertEquals(1, bkk.asked.count { it == "A" })
    }

    @Test fun `the reminder's stop is asked about even when no card shows it`() {
        val bkk = FakeBkk()
        sync(start(FAV, reminder = "X"), bkk)
        assertTrue("X" in bkk.asked)
    }

    @Test fun `alerts on a line show even when nothing runs, and stay when BKK stops answering`() {
        val bkk = FakeBkk(alerts = mapOf("BKK_3040" to listOf(alert("x"), alert("over", end = NOW - 1))))
        val (first, _) = sync(start(FAV), bkk)
        assertEquals(listOf("x" to listOf(TRAM_4)), first.boards.getValue("A").alerts.map { it.id to it.lines })
        bkk.alerts = null
        val (second, _) = sync(start(FAV, boards = first.boards, now = NOW + 600).copy(alerts = first.alerts), bkk)
        assertEquals(listOf("x"), second.boards.getValue("A").alerts.map { it.id })
        assertEquals(NOW, second.alerts.at) // requested again with the next sync
    }

    @Test fun `the nearest card follows the phone`() {
        val (r, _) = sync(start(FAV, card(STOP_B, FOUR), here = at(STOP_B)), FakeBkk())
        assertEquals("B", r.nearest)
    }

    @Test fun `a card edited during a sync keeps the edit, and what BKK said`() {
        val s = start(FAV)
        val a = runBlocking { fetch(planSync(s), FakeBkk()) }
        // The user changes the card while the sync is running
        val edited = listOf(FAV.copy(stops = listOf(STOP_A.copy(walkMin = 6))).withLine(SIX, listOf(STOP_A.copy(walkMin = 6))))
        val f = joined(edited.map { it.saved() }, learned(Facts(), edited, a, NOW)).single()
        assertEquals(6, f.stops.single().walkMin)
        assertEquals(listOf("4", "6"), f.lines.map { it.sn })
        assertEquals(listOf("BKK_3040"), f.stops.single().routes)
    }

    @Test fun `what is known of stops no longer on a card is dropped`() {
        val known = Facts(mapOf("A" to StopFacts(1.0, 2.0), "gone" to StopFacts()), mapOf(LineId(Kind.BUS, "7") to Path(NOW, emptyList(), emptyList())))
        val k = learned(known, listOf(FAV), Answers(emptyMap()), NOW)
        assertEquals(mapOf("A" to StopFacts(1.0, 2.0)), k.stops)
        assertTrue(k.paths.isEmpty())
    }
}
