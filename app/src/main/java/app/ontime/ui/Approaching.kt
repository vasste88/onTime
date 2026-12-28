package app.ontime.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import app.ontime.R
import app.ontime.bkk.Futar
import app.ontime.rules.Around
import app.ontime.rules.Dep
import app.ontime.rules.LineId
import app.ontime.rules.Path
import app.ontime.rules.Vehicle
import app.ontime.rules.approach
import app.ontime.rules.ask
import app.ontime.rules.followed
import app.ontime.rules.withVehicle
import app.ontime.text.approachText
import app.ontime.text.lineColors
import app.ontime.text.stripColor
import app.ontime.text.vehicleIcon

// The vehicle on its way to the boarding stop

private const val POLL_MS = 15_000L
/** Longest section of the route shown; with a vehicle further away only the text is shown. */
private const val STRIP_MAX = 7

/** Requests the position of a trip's vehicle every 15 seconds while the screen is visible; null for no [trip]. */
@Composable
private fun rememberVehicle(trip: String?): Vehicle? {
    val key = stored { it.choices.key }
    val owner = LocalLifecycleOwner.current
    var v by remember(trip) { mutableStateOf<Vehicle?>(null) }
    LaunchedEffect(trip, key, owner) {
        if (trip == null || key.isBlank()) return@LaunchedEffect
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                // Keeps the last position after an error, until it is outdated
                ask { Futar.vehicle(key, trip) }.onSuccess { v = it }
                delay(POLL_MS)
            }
        }
    }
    return v
}

/**
 * Shows how far the vehicle of a departure is from its stop, and on a line where it is if the route [path] is known
 * and it is close. A tap opens the list of the stops.
 */
@Composable
fun Approaching(d: Dep, path: Path?, now: Long, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val v = rememberVehicle(d.trip.takeIf { followed(d, now) }) ?: return
    val a = v.approach(d.stop, now) ?: return
    val name = path?.routes?.flatten()?.firstOrNull { it.id == a.last }?.name
    val around = path?.withVehicle(d.stop, v, minOf(STRIP_MAX, a.away + 2), now)?.takeIf { it.vehicle != null }
    var open by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(if (open) R.string.veh_hide_stops else R.string.veh_show_stops)
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .then(if (around != null) Modifier.clickable(onClickLabel = label) { open = !open } else Modifier)
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (around == null) VehicleDot(d.line, 24.dp)
            Text(approachText(ctx, a), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
            if (name != null && a.away > 0) Text(
                stringResource(R.string.veh_now, name), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f, fill = false),
            )
            if (around != null) Text(if (open) "▴" else "▾", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (around != null) if (open) VehicleStrip(d.line, around) else VehicleLine(d.line, around)
    }
}

/**
 * The stops from left to right, ending at the boarding stop, the only one with its name. The vehicle glides to its new
 * position.
 */
@Composable
private fun VehicleLine(line: LineId, a: Around) {
    val pos = a.vehicle ?: return
    if (a.here == 0) return // The first stop of the line
    val color = Color(stripColor(line))
    val at by animateFloatAsState(pos.toFloat(), tween(1500), label = "vehicle")
    Column {
        BoxWithConstraints(Modifier.fillMaxWidth().height(28.dp), contentAlignment = Alignment.CenterStart) {
            val step = (maxWidth - 28.dp) / a.here
            Box(Modifier.padding(horizontal = 14.dp).fillMaxWidth().height(5.dp).background(color))
            for (i in 0 until a.here) Box(Modifier.offset(x = step * i + 8.dp)) { StopDot(color, 12.dp) }
            BoardingDot(28.dp, Modifier.offset(x = step * a.here))
            VehicleDot(line, 28.dp, Modifier.offset(x = step * at))
        }
        Text(
            a.names[a.here], fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The stops from top to bottom with their names, and the vehicle. */
@Composable
private fun VehicleStrip(line: LineId, a: Around) {
    val pos = a.vehicle ?: return
    val color = Color(stripColor(line))
    val row = with(LocalDensity.current) { 28.sp.toDp() } // Grows with the font size
    val at by animateFloatAsState(pos.toFloat(), tween(1500), label = "vehicle")
    Box(Modifier.fillMaxWidth()) {
        Canvas(Modifier.width(28.dp).height(row * a.names.size)) { rail(color, walk = false, 0f, size.height) }
        Column {
            a.names.forEachIndexed { i, stop ->
                val here = i == a.here
                Row(Modifier.height(row), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) {
                        if (here) BoardingDot(24.dp) else StopDot(color, 12.dp)
                    }
                    Text(
                        stop, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (here) FontWeight.Bold else FontWeight.Normal,
                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 10.dp).alpha(if (i < pos) 0.5f else 1f),
                    )
                }
            }
        }
        VehicleDot(line, 28.dp, Modifier.offset(y = row * (at + 0.5f) - 14.dp))
    }
}

/** The boarding stop: a walking figure on a green circle. */
@Composable
private fun BoardingDot(size: Dp, modifier: Modifier = Modifier) =
    Box(modifier.size(size).background(okGreen(), CircleShape), contentAlignment = Alignment.Center) {
        val ink = if (isSystemInDarkTheme()) Ink else Color.White
        Icon(painterResource(R.drawable.ic_walk), contentDescription = null, tint = ink, modifier = Modifier.size(size * 0.7f))
    }

/** A vehicle: its symbol on a circle in the color of the line. */
@Composable
private fun VehicleDot(line: LineId, size: Dp, modifier: Modifier = Modifier) {
    val (bg, fg) = lineColors(line)
    Box(
        modifier.size(size).background(Color(bg), CircleShape).border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(vehicleIcon(line.kind)), contentDescription = null, tint = Color(fg), modifier = Modifier.size(size * 0.6f))
    }
}
