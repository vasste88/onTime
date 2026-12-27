package app.ontime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import app.ontime.rules.WidgetPlan
import app.ontime.rules.planWidget
import app.ontime.rules.sizesFor

class WidgetPlanTest {
    @Test fun `a widget gets a layout for a fifth more height, where that changes anything`() {
        assertEquals(listOf(230 to 295, 230 to 359), sizesFor(326, 295))
        assertEquals(listOf(230 to 57), sizesFor(326, 57)) // one-row layout
        assertEquals(listOf(110 to 150, 110 to 183), sizesFor(160, 150))
    }

    private fun plan(h: Int, alert: Int = 0, departures: Int = 1, several: Boolean = false, route: Boolean = true, font: Float = 1f) =
        planWidget(h.toFloat(), font, alert, footer = false, several, departures, route)

    @Test fun `a widget reported too low still shows the stops`() {
        // Sizes observed on a launcher reporting about 80% of the actual height
        for (h in 190..193) assertEquals(WidgetPlan(1, 1, 3), plan(h, alert = 50))
        assertEquals(WidgetPlan(0, 1, 3), plan(188, alert = 50)) // alert reduced to a marker
        assertEquals(6, plan(296, alert = 50).stops)
    }

    @Test fun `from 170 dp on there are always stops, whatever else there is`() {
        for (h in 170..520) for (alert in listOf(0, 50, 80)) for (n in 1..12) for (several in listOf(false, true)) {
            val p = plan(h, alert, n, several)
            assertTrue("$h $alert $n $several: $p", p.stops >= 3 && p.rows in 1..minOf(6, n))
            // The content must not exceed the height
            val used = 78 + (if (p.alertLines == 0) 0 else 4 + 16 * p.alertLines) + 38 + (p.rows - 1) * (if (several) 40 else 34) + p.stops * (if (p.stops == 3) 18 else 24)
            assertTrue("$h $alert $n $several: $p uses $used", used <= h)
        }
    }

    @Test fun `an approaching vehicle gets room before later departures, if it fits`() {
        fun with(stops: Int, h: Int = 321) = planWidget(h.toFloat(), 1f, 0, footer = false, several = false, departures = 9, hasRoute = true, stops = stops)
        assertEquals(WidgetPlan(0, 4, 4), with(0))
        assertEquals(WidgetPlan(0, 3, 5), with(5))
        assertEquals(WidgetPlan(0, 1, 8), with(8))
        assertEquals(with(0), with(9)) // too far away to fit
        assertEquals(with(0, 180), with(5, 180))
    }

    @Test fun `without a known route, departures get the room`() {
        assertEquals(WidgetPlan(0, 3, 0), plan(209, departures = 9, route = false))
        assertEquals(WidgetPlan(1, 1, 0), plan(209, alert = 50, route = false))
    }

    @Test fun `larger letters need a higher widget`() {
        assertEquals(0, plan(180, font = 1.3f).stops)
        assertEquals(3, plan(209, font = 1.3f).stops)
    }
}
