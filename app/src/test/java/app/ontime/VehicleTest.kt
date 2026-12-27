package app.ontime

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import app.ontime.bkk.Futar
import app.ontime.rules.Approach
import app.ontime.rules.Dep
import app.ontime.rules.Kind
import app.ontime.rules.Pass
import app.ontime.rules.Path
import app.ontime.rules.Vehicle
import app.ontime.rules.approach
import app.ontime.rules.followed
import app.ontime.rules.halves
import app.ontime.rules.withVehicle

class VehicleTest {
    private val ids = "ABCDEFGHIJ".map { "$it" }
    private val path = Path(NOW, listOf("G"), listOf(ids.map { Pass(it, "Stop $it") }))
    private fun at(pos: Double, time: Long = NOW) = Vehicle(ids, pos, time)

    private fun answer(vehicle: String) = Futar.parseVehicle(
        Json.parseToJsonElement("""{"data":{"entry":{$vehicle"stopTimes":[{"stopId":"A"},{"stopId":"B"},{"stopId":"C"}]}}}""").jsonObject,
    )

    @Test fun `the position is read from BKK's answer`() {
        fun on(stop: String, status: String, percent: String) =
            answer(""""vehicle":{"stopId":"$stop","status":"$status","stopDistancePercent":$percent,"lastUpdateTime":$NOW},""")?.pos
        assertEquals(1.86, on("C", "IN_TRANSIT_TO", "86")!!, 0.001)
        assertEquals(1.0, on("B", "STOPPED_AT", "100")!!, 0.001)
        assertEquals(0.5, on("B", "IN_TRANSIT_TO", "null")!!, 0.001)
        assertEquals(0.0, on("A", "IN_TRANSIT_TO", "40")!!, 0.001)
        assertNull(on("X", "STOPPED_AT", "100")) // not a stop of this trip
        assertNull(answer(""""vehicle":null,""")) // the metro
        assertNull(answer(""))
    }

    @Test fun `the stops left are counted, rounded up`() {
        assertEquals(Approach(2, "E"), at(4.4).approach("G", NOW))
        assertEquals(Approach(1, "F"), at(5.0).approach("G", NOW))
        assertEquals(Approach(0, "G"), at(6.0).approach("G", NOW))
        assertNull(at(6.1).approach("G", NOW)) // passed
        assertNull(at(2.0).approach("X", NOW))
        assertNull(at(2.0, NOW - 91).approach("G", NOW)) // outdated
    }

    @Test fun `the strip makes room for the vehicle`() {
        fun shown(pos: Double, max: Int) = path.withVehicle("G", at(pos), max, NOW)!!.let { a ->
            a.names.joinToString("") { it.takeLast(1) } + "@" + a.here to a.vehicle?.let { Math.round(it * 10) / 10.0 }
        }
        assertEquals("FGHI@1" to 0.5, shown(5.5, 4)) // fits as it is
        assertEquals("DEFG@3" to 0.2, shown(3.2, 4)) // starts at the vehicle
        assertEquals("FGHI@1" to null, shown(2.9, 4)) // too far
        assertEquals("FGHI@1" to 1.0, shown(6.0, 4))
        assertEquals(null, path.withVehicle("G", null, 4, NOW)!!.vehicle)
        assertNull(path.withVehicle("X", at(1.0), 4, NOW))
    }

    @Test fun `only live departures of the next 20 minutes are followed, and never the metro`() {
        assertTrue(followed(Dep(NOW + 600, true, 0, "t", Kind.TRAM, "4"), NOW))
        assertFalse(followed(Dep(NOW + 600, false, 0, "t", Kind.TRAM, "4"), NOW))
        assertFalse(followed(Dep(NOW + 600, true, 0, "", Kind.TRAM, "4"), NOW))
        assertFalse(followed(Dep(NOW + 1300, true, 0, "t", Kind.TRAM, "4"), NOW))
        assertFalse(followed(Dep(NOW + 600, true, 0, "t", Kind.SUBWAY, "4"), NOW))
    }

    @Test fun `positions in the widget are at a stop or midway`() =
        assertEquals(listOf(1.0, 1.5, 1.5, 2.0), listOf(1.2, 1.3, 1.7, 1.8).map(::halves))
}
