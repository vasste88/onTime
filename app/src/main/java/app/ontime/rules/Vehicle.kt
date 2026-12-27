package app.ontime.rules

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Position of the vehicle of a trip.
 *
 * [stops] are the ids of all stops of the trip. [pos] is the position on that list: 2.0 at the third stop, 2.4 on
 * the way to the fourth. [at] is the time of the report in epoch seconds.
 */
data class Vehicle(val stops: List<String>, val pos: Double, val at: Long)

/** Age from which a position is no longer shown. */
private const val VEHICLE_KEPT_S = 90L
/** Time before a departure from which its vehicle is followed. */
private const val FOLLOW_S = 20 * 60L

/**
 * Position from BKK's report: the vehicle is on the way to stop [to], having covered [percent] of the distance, or
 * standing there.
 */
fun vehiclePos(to: Int, standing: Boolean, percent: Int?): Double =
    if (standing || to == 0) to.toDouble() else to - 1 + (percent ?: 50).coerceIn(0, 99) / 100.0

/** Whether to follow the vehicle of a departure. BKK reports no positions for the metro. */
fun followed(d: Dep, now: Long) =
    d.live && d.type != Kind.SUBWAY && d.trip.isNotEmpty() && d.t - now in -60..FOLLOW_S

/** The approaching vehicle: stops left to the boarding stop (0 = there), and the id of the last stop reached. */
data class Approach(val away: Int, val last: String)

/** Null if the position is outdated, or the vehicle does not stop there or has passed it. */
fun Vehicle.approach(stop: String, now: Long): Approach? {
    if (now - at > VEHICLE_KEPT_S) return null
    val left = stops.indexOf(stop) - pos
    return if (left < 0) null else Approach(ceil(left).toInt(), stops[floor(pos).toInt()])
}

/**
 * Section of the route with the boarding stop [stop] and the vehicle, in up to [max] stops. The vehicle is omitted if
 * it is too far away to fit.
 */
fun Path.withVehicle(stop: String, v: Vehicle?, max: Int, now: Long): Around? {
    val usual = around(stop, max) ?: return null
    val a = v?.approach(stop, now) ?: return usual
    val names = routes.first { r -> r.any { it.id == stop } }
    val here = names.indexOfFirst { it.id == stop }
    val last = names.indexOfFirst { it.id == a.last }
    // The route may be a different variant than the trip
    if (last < 0 || last > here || here - last > max - 1) return usual
    val pos = (last + (v.pos - floor(v.pos))).coerceAtMost(here.toDouble())
    if (last >= here - usual.here) return usual.copy(vehicle = pos - (here - usual.here))
    val to = minOf(names.size, last + max)
    return Around(names.subList(last, to).map { it.name }, here - last, moreBefore = last > 0, moreAfter = to < names.size, vehicle = pos - last)
}

/** Rounds a position to halves: at a stop, or midway between two. */
fun halves(pos: Double): Double = (pos * 2).roundToInt() / 2.0
