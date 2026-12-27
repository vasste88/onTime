package app.ontime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import app.ontime.rules.Favorite
import app.ontime.rules.Kind
import app.ontime.rules.Line
import app.ontime.rules.LineId
import app.ontime.rules.Picked
import app.ontime.rules.Pos
import app.ontime.rules.Stop
import app.ontime.rules.Walk
import app.ontime.rules.boardings
import app.ontime.rules.metersTo
import app.ontime.rules.nearestFavorite
import app.ontime.rules.pickStop
import app.ontime.rules.walkTo
import app.ontime.rules.wayDownS

class StopPickTest {
    private val both = listOf(STOP_A, STOP_B)
    private fun at(s: Stop, northM: Double = 0.0, acc: Float? = 20f) = Pos(s.lat!! + northM / 111_195, s.lon!!, acc)

    @Test fun `distance is right`() = assertEquals(1000.8, metersTo(at(STOP_A), STOP_B)!!, 1.0)

    @Test fun `without a position the last stop stays, else the first`() {
        assertEquals(Picked(STOP_B, false), pickStop(both, null, "B"))
        assertEquals(Picked(STOP_A, false), pickStop(both, null, null))
        assertEquals(Picked(null, false), pickStop(emptyList(), null, null))
    }

    @Test fun `the nearest wins, but only by 150 m over the one shown`() {
        assertEquals(Picked(STOP_B, true), pickStop(both, at(STOP_B), "A"))
        // 560 m from A and 440 m from B: below the threshold of 150 m
        assertEquals(Picked(STOP_A, true), pickStop(both, at(STOP_A, 560.0), "A"))
        assertEquals(Picked(STOP_B, true), pickStop(both, at(STOP_A, 560.0), null))
        assertEquals(Picked(STOP_B, true), pickStop(both, at(STOP_A, 600.0), "A"))
    }

    @Test fun `stops without a known position are not guessed at`() {
        val unknown = Stop("C", "?")
        assertEquals(Picked(STOP_B, true), pickStop(listOf(unknown, STOP_B), at(STOP_B), "C"))
        assertEquals(Picked(unknown, false), pickStop(listOf(unknown, Stop("D", "?")), at(STOP_B), null))
    }

    @Test fun `walk time`() {
        val home = STOP_A.copy(walkMin = 5)
        assertEquals(Walk(300), walkTo(home, null))
        assertEquals(Walk(null), walkTo(STOP_A, null))
        assertTrue(walkTo(home, at(STOP_A, 50.0)).atStop)
        assertEquals(Walk(300), walkTo(home, at(STOP_A, 400.0))) // the time set by the user
        assertEquals(975.0, walkTo(home, at(STOP_A, 1000.0)).s!!.toDouble(), 2.0) // estimate: 1000 m × 1.3 at 80 m/min
        assertTrue(walkTo(home, at(STOP_A, 1000.0)).est)
        assertEquals(Walk(300), walkTo(home, at(STOP_A, 1000.0, acc = 500f))) // insufficient accuracy
        assertEquals(Walk(null), walkTo(home, at(STOP_A, 5000.0))) // above the limit
    }

    /** A card with a metro line at two stops and a bus line at another stop. */
    private val m2 = Line(LineId(Kind.SUBWAY, "M2"))
    private val bus = Line(LineId(Kind.BUS, "7"))
    private val busA = STOP_A.copy(id = "a", lat = STOP_A.lat!! + 0.002)
    private val home = Favorite("h").withLine(m2, both).withLine(bus, listOf(busA))

    @Test fun `each line is taken from its own nearest stop`() {
        // The bus stop is the nearest, but the metro is shown as well
        val at = boardings(home, at(busA), emptyList())
        assertEquals(listOf("A" to listOf(m2.id), "a" to listOf(bus.id)), at.map { it.id to it.lines })
        assertTrue(at[1].atStop)
        assertTrue(at[0].near && at[0].walkEst)
        // Near stop B
        assertEquals(listOf("B", "a"), boardings(home, at(STOP_B), at).map { it.id })
        // Without a position
        assertEquals(listOf("B", "a"), boardings(home, null, boardings(home, at(STOP_B), at)).map { it.id })
    }

    @Test fun `lines from the same stop share it`() =
        assertEquals(listOf(listOf(TRAM_4, TRAM_6)), boardings(card(STOP_A, FOUR, SIX), null, emptyList()).map { it.lines })

    @Test fun `the nearest card is the one with the nearest stop`() {
        val b = card(STOP_B, FOUR)
        assertEquals("B", nearestFavorite(listOf(FAV, b), at(STOP_B), "A"))
        assertEquals("A", nearestFavorite(listOf(FAV, b), at(STOP_A, 560.0), "A")) // below the threshold
        assertNull(nearestFavorite(listOf(FAV, b), null, "A"))
    }

    @Test fun `estimates to a deep metro include the way down`() {
        val here = at(STOP_A, 400.0)
        val street = walkTo(STOP_A, here).s!!
        assertEquals(Walk(street + 120, est = true), walkTo(STOP_A, here, wayDownS(m2.id)))
        assertEquals(0L, wayDownS(LineId(Kind.SUBWAY, "M1")))
        assertEquals(0L, wayDownS(TRAM_4))
        assertEquals(Walk(300), walkTo(STOP_A.copy(walkMin = 5), here, 120)) // times set by the user are not adjusted
        val m2 = Favorite("h").withLine(this.m2, listOf(STOP_A))
        assertEquals(street + 120, boardings(m2, here, emptyList()).single().walkS)
    }
}
