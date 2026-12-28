package app.ontime

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import app.ontime.bkk.Futar
import app.ontime.rules.Journey
import app.ontime.rules.Kind
import app.ontime.rules.LineId
import app.ontime.rules.Place
import app.ontime.rules.RawDep
import app.ontime.rules.Step
import app.ontime.rules.StopDepartures
import app.ontime.rules.Walk
import app.ontime.rules.chosenAfterReminder
import app.ontime.rules.followed
import app.ontime.rules.id
import app.ontime.rules.inOrder
import app.ontime.rules.journeyOf
import app.ontime.rules.leaveFor
import app.ontime.rules.newId
import app.ontime.rules.panelRoute
import app.ontime.rules.remindedBy
import app.ontime.rules.with
import app.ontime.rules.withHome

class JourneyTest {
    private fun leg(mode: String, start: Int, end: Int, from: String, to: String, more: String = "") =
        """{"mode":"$mode","startTime":${(NOW + start) * 1000},"endTime":${(NOW + end) * 1000},"realTime":${mode == "TRAM"},"distance":100.4,
            "from":{"name":"$from"},"to":{"name":"$to"}$more}"""

    private fun plan(vararg legs: String) =
        Futar.parsePlan(Json.parseToJsonElement("""{"data":{"entry":{"plan":{"itineraries":[{"legs":[${legs.joinToString()}]}]}}}}""").jsonObject)

    @Test fun `an answer of BKK becomes steps, with the walks between two rides joined`() {
        val j = plan(
            leg("WALK", 0, 89, "from", "Blaha Lujza tér M"),
            leg("TRAM", 89, 149, "Blaha Lujza tér M", "Rákóczi tér M", ""","routeShortName":"4","headsign":"Újbuda-központ M""""),
            leg("WALK", 149, 263, "Rákóczi tér M", "Rákóczi tér"),
            leg("WALK", 263, 323, "Rákóczi tér", "Rákóczi tér"),
            leg("SUBWAY", 406, 751, "Rákóczi tér", "Móricz Zsigmond körtér", ""","routeShortName":"M4","headsign":"Kelenföld","intermediateStops":[{"name":"Kálvin tér"},{"name":"Fővám tér"}]"""),
            leg("WALK", 751, 859, "Móricz Zsigmond körtér", "to"),
        ).single()
        assertEquals(listOf(null, TRAM_4, null, LineId(Kind.SUBWAY, "M4"), null), j.steps.map { it.line })
        assertEquals(listOf(89L, 60L, 174L, 345L, 108L), j.steps.map { it.seconds })
        assertEquals(NOW, j.leave)
        assertEquals(NOW + 859, j.arrive)
        assertEquals(Step(TRAM_4, NOW + 89, NOW + 149, "Újbuda-központ M", "Blaha Lujza tér M", "Rákóczi tér M", true, 100), j.rides[0])
        assertEquals(listOf("Kálvin tér", "Fővám tér"), j.rides[1].stops)
        assertEquals(listOf(100, 200), j.steps.filter { it.walk }.map { it.metres }.take(2))
        // The start and the destination have no name; each point names where the step begins
        assertEquals(listOf(null, "Blaha Lujza tér M", "Rákóczi tér M", "Rákóczi tér", "Móricz Zsigmond körtér", null), j.points.map { it.name })
        assertEquals(listOf(0L, 0L, 83L, 0L, 0L, 0L), j.points.map { it.wait })
        assertEquals(j.arrive, j.points.last().at)
        assertEquals(listOf(true, false), j.rides.map { it.live })
    }

    @Test fun `no way there is an empty list`() {
        assertEquals(emptyList<Journey>(), Futar.parsePlan(Json.parseToJsonElement("""{"data":{"entry":{"plan":{"itineraries":[]}}}}""").jsonObject))
        assertNull(journeyOf(emptyList()))
    }

    @Test fun `the earliest arrival comes first, and what has left is dropped`() {
        fun way(leave: Int, arrive: Int) = Journey(listOf(Step(LineId(Kind.BUS, "7"), NOW + leave * 60, NOW + arrive * 60)))
        assertEquals(
            listOf(way(4, 15), way(2, 15), way(1, 20)),
            listOf(way(1, 20), way(-3, 10), way(2, 15), way(4, 15), way(2, 15)).inOrder(NOW),
        )
    }

    @Test fun `a place is replaced where it was, and a new one gets its own id`() {
        val home = Place(Place.HOME, "A utca 1.", 47.5, 19.1)
        val work = Place("p1", "B utca 2.", 47.4, 19.0, "Munkahely")
        assertEquals("p1", listOf(home).newId())
        assertEquals("p3", listOf(home, work, work.copy(id = "p2")).newId())
        val moved = home.copy(address = "C utca 3.")
        assertEquals(listOf(moved, work), emptyList<Place>().with(home).with(work).with(moved))
    }

    @Test fun `the reminder of a route is for its first ride and keeps the walk of the route`() {
        val ride = Step(TRAM_4, NOW + 1200, NOW + 1500, head = "Újbuda", from = "Blaha Lujza tér", trip = "t", fromId = "A")
        val j = Journey(listOf(Step(null, NOW + 900, NOW + 1100), ride))
        val l = leaveFor(j, 60)!!
        assertEquals(300L, l.walkS)
        assertEquals(NOW + 900 - 60, l.ringAt)
        assertTrue(j.remindedBy(l))
        // The stop may also be on a card with another walk
        val late = StopDepartures(listOf(RawDep(TRAM_4, "", NOW + 1260, true, 60, tripId = "t")), null, null)
        assertEquals(NOW + 960 - 60, followed(l, late, Walk(60))?.ringAt)
        assertNull(leaveFor(Journey(listOf(Step(null, NOW, NOW + 600))), 0)) // only a walk
    }

    @Test fun `the panel shows the selected route, then the one with the reminder, then the first`() {
        fun way(trip: String) = Journey(listOf(Step(TRAM_4, NOW + 600, NOW + 900, trip = trip, fromId = "A")))
        val ways = listOf(way("a"), way("b"), way("c"))
        val reminder = leaveFor(ways[1], 0)
        assertEquals(ways[0], ways.panelRoute(null, null))
        assertEquals(ways[1], ways.panelRoute(null, reminder))
        assertEquals(ways[2], ways.panelRoute(ways[2].id, reminder))
        assertEquals(ways[1], ways.panelRoute("gone", reminder))
        assertNull(emptyList<Journey>().panelRoute(null, reminder))
        // A new reminder is shown instead of another selection; cancelling one changes nothing
        assertNull(chosenAfterReminder("c", "b", on = true))
        assertEquals("b", chosenAfterReminder("b", "b", on = true))
        assertEquals("c", chosenAfterReminder("c", "b", on = false))
    }

    @Test fun `home comes first, also without an address`() {
        val home = Place(Place.HOME, "A utca 1.", 47.5, 19.1)
        val work = Place("p1", "B utca 2.", 47.4, 19.0, "Munkahely")
        assertEquals(listOf(Place.HOME to home, "p1" to work), listOf(work, home).withHome())
        assertEquals(listOf(Place.HOME to null, "p1" to work), listOf(work).withHome())
    }
}
