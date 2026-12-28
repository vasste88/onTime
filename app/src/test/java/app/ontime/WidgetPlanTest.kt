package app.ontime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import app.ontime.rules.TALL
import app.ontime.rules.WidgetPlan
import app.ontime.rules.planWidget
import app.ontime.rules.sizesFor

class WidgetPlanTest {
    @Test fun `a widget gets a layout for a fifth more height, where that changes anything`() {
        assertEquals(listOf(230 to 295, 230 to 359), sizesFor(326, 295))
        assertEquals(listOf(230 to 57), sizesFor(326, 57)) // one-row layout
        assertEquals(listOf(110 to 150, 110 to 183), sizesFor(160, 150))
    }

    private fun plan(h: Int, alert: Int = 0, later: Int = 0, route: Boolean = true, font: Float = 1f, stops: Int = 3) =
        planWidget(h.toFloat(), font, alert, footer = false, later, route, stops)

    /** Height used at normal font size, with the stops compressed. */
    private fun used(h: Int, p: WidgetPlan) =
        22 + (if (h >= TALL) 76 else 45) + 36 + (if (p.alertLines == 0) 0 else 4 + 16 * p.alertLines) + p.rows * 30 + p.stops * 18

    @Test fun `from 170 dp on there are always stops, whatever else there is`() {
        for (h in 170..520) for (alert in listOf(0, 50, 80)) for (later in 0..3) for (stops in 0..8) {
            val p = plan(h, alert, later, stops = stops)
            assertTrue("$h $alert $later $stops: $p", p.stops >= 3 && p.rows in 0..later)
            assertTrue("$h $alert $later $stops: $p uses ${used(h, p)}", used(h, p) <= h)
        }
    }

    @Test fun `nothing exceeds the height without a route either`() {
        for (h in 150..520) for (alert in listOf(0, 50, 80)) for (later in 0..3) {
            val p = plan(h, alert, later, route = false)
            assertEquals(0, p.stops)
            assertTrue("$h $alert $later: $p uses ${used(h, p)}", used(h, p) <= h)
        }
    }

    @Test fun `an approaching vehicle gets room before later departures, if it fits`() {
        assertEquals(WidgetPlan(0, 3, 4), plan(321, later = 3))
        assertEquals(WidgetPlan(0, 2, 5), plan(321, later = 3, stops = 5))
        assertEquals(plan(321, later = 3), plan(321, later = 3, stops = 9)) // too far away to fit
    }

    @Test fun `an alert is reduced to its mark before the stops are omitted`() {
        assertEquals(WidgetPlan(0, 0, 3), plan(175, alert = 50))
        assertEquals(1, plan(250, alert = 50).alertLines)
    }

    @Test fun `larger letters need a higher widget`() {
        assertEquals(0, plan(180, font = 1.3f).stops)
        assertEquals(4, plan(260, font = 1.3f).stops)
    }
}
