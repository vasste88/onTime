package app.ontime

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import app.ontime.bkk.Futar
import app.ontime.rules.Alert
import app.ontime.rules.Board
import app.ontime.rules.Favorite
import app.ontime.rules.Kind
import app.ontime.rules.Leave
import app.ontime.rules.RawDep
import app.ontime.rules.StopDepartures
import app.ontime.rules.SyncPlan
import app.ontime.rules.Walk
import app.ontime.rules.board
import app.ontime.rules.boardings
import app.ontime.rules.followed
import app.ontime.rules.leaveFor
import app.ontime.rules.nextCheck
import app.ontime.rules.unseenAlerts

class SyncPlanTest {
    @Test fun `syncs more often as the time to leave comes closer`() {
        assertEquals(SyncPlan.NEAR_S, SyncPlan.intervalS(board(8, 30)))
        assertEquals(SyncPlan.SOON_S, SyncPlan.intervalS(board(15)))
        assertEquals(SyncPlan.FAR_S, SyncPlan.intervalS(board(25)))
        assertEquals(SyncPlan.NEAR_S, SyncPlan.intervalS(board(25, walkMin = 16))) // leave time in 9 minutes
        assertEquals(SyncPlan.FAR_S, SyncPlan.intervalS(board()))
    }

    @Test fun `what is due`() {
        assertTrue(SyncPlan.due(null, NOW))
        assertFalse(SyncPlan.due(board(25), NOW + 60))
        assertTrue(SyncPlan.due(board(25), NOW + 115))
        assertTrue(SyncPlan.due(board(25, error = "offline"), NOW))
        // After failures of BKK the waiting time grows, up to the longest regular interval
        fun failed(n: Int) = board(8, error = "down").copy(fails = n, tried = NOW)
        listOf(1 to 25L, 2 to 55L, 3 to 115L, 9 to 115L).forEach { (n, s) ->
            assertFalse(SyncPlan.due(failed(n), NOW + s - 1))
            assertTrue(SyncPlan.due(failed(n), NOW + s))
        }
        assertFalse(SyncPlan.anyDue(emptyList(), emptyMap(), NOW))
        assertTrue(SyncPlan.anyDue(listOf(FAV), emptyMap(), NOW)) // no board yet
    }
}

class ReminderTest {
    private val l = Leave(Kind.TRAM, "4", "Jászai Mari tér", "Blaha Lujza tér", "trip", NOW + 1800, walkS = 300, stopId = "A")
    private fun at(min: Int?, vararg canceled: String) = StopDepartures(
        listOfNotNull(min?.let { RawDep(TRAM_4, "Jászai Mari tér", NOW + it * 60, true, 0, "BKK_3040", "trip") }),
        null, null, canceled = canceled.toSet(),
    )

    @Test fun `moves with the departure, and with the walk when known`() {
        assertEquals(NOW + 35 * 60, followed(l, at(35), null)?.t)
        assertEquals(300L, followed(l, at(35), null)?.walkS)
        assertEquals(120L, followed(l, at(35), Walk(120))?.walkS)
        assertEquals(0L, followed(l, at(35), Walk(0, atStop = true))?.walkS)
    }

    @Test fun `a cancelled departure ends it, a missing one does not`() {
        assertNull(followed(l, at(null, "trip"), null))
        assertEquals(l, followed(l, at(null, "other"), null))
    }

    @Test fun `rings at the leave time as the countdown turns to now`() {
        assertEquals(NOW + 1800 - 300 - 30, l.fireAt)
        assertEquals(NOW + 1800 - 120 - 30, l.copy(walkS = 0).fireAt) // default of 2 minutes without a walk
        assertEquals(NOW + 1800 - 300 - 180 - 30, l.copy(leadS = 180).fireAt)
    }

    @Test fun `says the minutes really left, not those of the setting`() {
        val early = l.copy(leadS = 180) // leave at NOW + 1500
        assertEquals(3, early.minutesLeft(early.fireAt))
        assertEquals(2, early.minutesLeft(NOW + 1500 - 120)) // set after the regular time
        assertEquals(0, early.minutesLeft(NOW + 1500 + 20))
        assertEquals(0, l.minutesLeft(l.fireAt)) // no lead time
    }

    @Test fun `looks up the time 10 and 4 minutes before ringing`() {
        val before = listOf(600L, 240L)
        assertEquals(NOW + 400, nextCheck(NOW + 1000, NOW, before))
        assertEquals(NOW + 760, nextCheck(NOW + 1000, NOW + 400, before))
        assertNull(nextCheck(NOW + 1000, NOW + 760, before))
    }

    @Test fun `remembers its stop`() {
        val b = board(10, walkMin = 5)
        val l = leaveFor(FAV, view(b, NOW).next.first(), 0)
        assertEquals("A", l.stopId)
        assertEquals("4", l.sn)
    }
}

class AlertNotesTest {
    @Test fun `an alert missing overnight is not new in the morning`() {
        val (new, seen) = unseenAlerts(setOf("a"), emptyMap(), NOW)
        assertEquals(listOf("a"), new)
        val (_, night) = unseenAlerts(emptySet(), seen, NOW + 6 * 3600)
        assertEquals(listOf("b"), unseenAlerts(setOf("a", "b"), night, NOW + 12 * 3600).first)
    }

    @Test fun `forgotten after a week`() =
        assertTrue(unseenAlerts(emptySet(), mapOf("a" to NOW), NOW + 8 * 24 * 3600).second.isEmpty())
}

/** Verifies the parsing of shortened BKK responses. */
class FutarTest {
    private fun json(s: String) = Json.parseToJsonElement(s).jsonObject
    private val answer = Futar.parseDepartures(json("""{"data": {
        "entry": {"stopTimes": [
          {"tripId": "t2", "stopHeadsign": "Jászai Mari tér [Fényvillamos]", "departureTime": ${NOW + 600}},
          {"tripId": "t1", "stopHeadsign": "Jászai Mari tér", "departureTime": ${NOW + 60}, "predictedDepartureTime": ${NOW + 180}, "alertIds": ["x"]},
          {"tripId": "t3", "stopHeadsign": "Jászai Mari tér", "departureTime": ${NOW + 900}, "canceled": true},
          {"tripId": "t4", "stopHeadsign": "Máshova", "departureTime": ${NOW + 900}}]},
        "references": {
          "routes": {"BKK_3040": {"id": "BKK_3040", "type": "TRAM", "shortName": "4"}, "BKK_3060": {"id": "BKK_3060", "type": "TRAM", "shortName": "6"}},
          "trips": {"t1": {"routeId": "BKK_3040"}, "t2": {"routeId": "BKK_3040"}, "t3": {"routeId": "BKK_3040"}, "t4": {"routeId": "BKK_3060"}},
          "stops": {"A": {"id": "A", "lat": 47.5, "lon": 19.1, "routeIds": ["BKK_3040", "BKK_3060"]}},
          "alerts": {"x": {"start": 1, "header": {"translations": {"hu": "Terelés", "en": "Diversion"}}}}}}}"""), "A")

    @Test fun `departures by time, cancelled ones apart`() {
        assertEquals(listOf("t1", "t2", "t4"), answer.deps.map { it.tripId })
        assertEquals(120L, answer.deps.first().delay)
        assertEquals(setOf("t3"), answer.canceled)
        assertEquals(47.5, answer.lat!!, 0.0)
        assertEquals(listOf("BKK_3040", "BKK_3060"), answer.routes)
    }

    private fun board(f: Favorite, got: Result<StopDepartures> = Result.success(answer), was: Board = Board(NOW - 60, emptyList())) =
        board(f, boardings(f, null, emptyList()), f.stops.associate { it.id to got }, was, NOW) { "offline" }

    @Test fun `a stop without an answer keeps its last times and says why`() {
        val was = board(FAV).copy(updated = NOW - 60)
        val b = board(FAV, Result.failure(Exception()), was)
        assertEquals(was.deps, b.deps)
        assertEquals("offline", b.error)
        assertEquals(NOW - 60, b.updated)
    }

    @Test fun `a board has its own lines' departures and alerts, special runs included`() {
        val b = board(FAV)
        assertEquals(listOf("t1", "t2"), b.deps.map { it.trip })
        assertEquals(setOf("Jászai Mari tér"), b.deps.map { it.head }.toSet())
        assertEquals(listOf("Terelés"), b.alerts.map { it.titleHu })
        assertEquals(listOf(TRAM_4), b.alerts.single().lines)
    }

    @Test fun `two lines from one stop are shown together, by time`() {
        val b = board(card(STOP_A, SIX, FOUR))
        assertEquals(listOf("4", "4", "6"), b.deps.map { it.sn })
        assertEquals(b.deps.sortedBy { it.t }, b.deps)
    }

    @Test fun `alerts of a route that has no departures`() {
        val a = Futar.parseRouteAlerts(json("""{"data": {"list": [{"id": "BKK_3040", "alertIds": ["x"]}, {"id": "BKK_3060", "alertIds": []}],
            "references": {"alerts": {"x": {"start": 1, "header": {"translations": {"hu": "Nem közlekedik"}}}}}}}"""))
        assertEquals("Nem közlekedik", a["BKK_3040"]?.single()?.titleHu)
        assertEquals(emptyList<Alert>(), a["BKK_3060"])
    }
}
