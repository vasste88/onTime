package app.ontime

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import app.ontime.rules.Around
import app.ontime.rules.Board
import app.ontime.rules.Facts
import app.ontime.rules.Favorite
import app.ontime.rules.Leave
import app.ontime.rules.Line
import app.ontime.rules.Pass
import app.ontime.rules.Path
import app.ontime.rules.SavedCard
import app.ontime.rules.Stop
import app.ontime.rules.StopFacts
import app.ontime.rules.joined
import app.ontime.rules.withNew

class FavoritesTest {
    @Test fun `a card comes apart for storage, and together again`() {
        val f = Favorite("A#2", listOf(STOP_A.copy(dir = "→ X", walkMin = 3, routes = listOf("BKK_3040")), STOP_B), listOf(FOUR.copy(at = listOf("A", "B")), SIX.copy(at = listOf("B"))))
        val facts = Facts().withStops(f.stops)
        assertEquals(listOf(f), joined(listOf(f.saved()), facts))
    }

    @Test fun `reads what version 1_0 stored`() {
        val json = Json { ignoreUnknownKeys = true }
        val card = json.decodeFromString<SavedCard>("""{"id":"A","stops":[{"id":"A","name":"Blaha Lujza tér"}],"lines":[{"type":"TRAM","sn":"4","routeId":"BKK_3040","at":["A"]}]}""")
        assertEquals(FAV.saved(), card)
        val facts = json.decodeFromString<Facts>("""{"stops":{},"paths":{"TRAM:4":{"asked":1,"stops":["A"],"routes":[]}}}""")
        assertEquals(setOf(TRAM_4), facts.paths.keys)
        val board = json.decodeFromString<Board>("""{"updated":1,"deps":[{"t":2,"live":true,"delay":0,"trip":"x","type":"TRAM","sn":"4","head":"h","stop":"A"}],"from":[{"id":"A","name":"Blaha Lujza tér","lines":["TRAM:4"]}]}""")
        assertEquals(TRAM_4, board.deps.single().line)
        assertEquals(listOf(TRAM_4), board.from.single().lines)
        val leave = json.decodeFromString<Leave>("""{"lineKey":"TRAM:4","type":"TRAM","sn":"4","head":"h","stopName":"s","trip":"x","t":2,"walkS":0}""")
        assertEquals(TRAM_4, leave.line)
    }

    @Test fun `a card's stops come and go with its lines`() {
        var f = FAV.withLine(SIX, listOf(STOP_A, STOP_B))
        assertEquals(listOf("A", "B"), f.stops.map { it.id })
        assertTrue(f.follows)
        f = f.withLine(SIX, emptyList())
        assertEquals(FAV, f)
        assertTrue(f.withLine(FOUR, emptyList()).lines.isEmpty())
    }

    @Test fun `adding to the same stop joins its card, else makes a new one`() {
        fun new(l: Line, vararg s: Stop) = Favorite(stops = s.toList(), lines = listOf(l.copy(at = s.map { it.id })))
        var l = withNew(emptyList(), listOf(new(FOUR, STOP_A.copy(walkMin = 3))))
        l = withNew(l, listOf(new(SIX, STOP_A)))
        assertEquals(listOf("4", "6"), l.single().lines.map { it.sn })
        l = withNew(l, listOf(new(FOUR, STOP_A, STOP_B)))
        assertEquals(listOf("A", "A#2"), l.map { it.id })
        assertEquals(3, l[1].stops[0].walkMin) // taken over from the existing card
    }

    private fun route(ids: String) = ids.split(" ").map { Pass(it, "Stop $it") }

    @Test fun `the stops around yours come from the line's route`() {
        val p = Path.of(listOf(route("X Y Z"), route("P Q A B C")), listOf("A", "B"), NOW)
        assertEquals(listOf(route("P Q A B C")), p.routes)
        assertEquals(Around(listOf("Stop Q", "Stop A", "Stop B"), 1, moreBefore = true, moreAfter = true), p.around("A", 3))
        assertEquals(Around(listOf("Stop P", "Stop Q", "Stop A"), 0, moreBefore = false, moreAfter = true), p.around("P", 3))
        assertEquals(null, p.around("X", 3))
    }

    @Test fun `more room shows more stops, first those ahead`() {
        val p = Path(NOW, emptyList(), listOf(route("1 2 3 4 5 6 7 8 9")))
        fun shown(id: String, max: Int) = p.around(id, max)!!.let { a -> a.names.map { it.last() }.joinToString("") + "@" + a.here }
        assertEquals("34567@1", shown("4", 5))
        assertEquals("2345678@2", shown("4", 7))
        assertEquals("3456789@5", shown("8", 7)) // near the terminus
        assertEquals("123456789@3", shown("4", 12)) // complete route
    }

    @Test fun `a line with branches keeps a route for each stop`() {
        val p = Path.of(listOf(route("A B C"), route("A B C D"), route("E B F")), listOf("A", "C", "E"), NOW)
        assertEquals(listOf(route("A B C D"), route("E B F")), p.routes) // C is the terminus of the shorter route
        assertTrue(Path.of(emptyList(), listOf("A"), NOW).routes.isEmpty())
    }

    @Test fun `a line's route is asked for again when its stops change`() {
        val facts = Facts(paths = mapOf(TRAM_4 to Path(NOW, listOf("A"), emptyList())))
        assertEquals(NOW, joined(listOf(FAV.saved()), facts).single().lines.single().path?.asked)
        assertEquals(null, joined(listOf(FAV.withLine(FOUR, listOf(STOP_A, STOP_B)).saved()), facts).single().lines.single().path)
    }

    @Test fun `a new stop brings its place, unless it is known`() {
        val k = Facts(mapOf("A" to StopFacts(), "B" to StopFacts(1.0, 2.0, listOf("x")))).withStops(listOf(STOP_A, STOP_B))
        assertEquals(StopFacts(STOP_A.lat, STOP_A.lon), k.stops["A"])
        assertEquals(StopFacts(1.0, 2.0, listOf("x")), k.stops["B"])
    }
}
