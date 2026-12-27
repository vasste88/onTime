package app.ontime.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import app.ontime.R
import app.ontime.rules.Dep
import app.ontime.rules.Journey
import app.ontime.rules.Point
import app.ontime.rules.Step
import app.ontime.text.hm
import app.ontime.text.stripColor

/** Distance from the top of a row to the center of its marker, level with the first line of text. */
private val MARK = 12.dp

/** Length in minutes, at least 1. */
internal fun mins(seconds: Long) = maxOf(1, (seconds / 60.0).roundToInt())

/**
 * A journey from top to bottom: rides as a line in their color, as in the widgets, and walks as dots. Tapping the
 * length of a ride shows the stops passed.
 */
@Composable
fun Timeline(j: Journey, destination: String, @DrawableRes icon: Int, now: Long) {
    Column(Modifier.fillMaxWidth()) {
        j.points.forEach { p ->
            var open by rememberSaveable(p.at, p.name) { mutableStateOf(false) }
            PointRow(p, p.name ?: if (p.next == null) destination else stringResource(R.string.route_here), icon, open, now) { open = !open }
            if (open) p.next?.stops?.forEach { StopRow(it, p.next) }
        }
    }
}

@Composable
private fun PointRow(p: Point, name: String, @DrawableRes icon: Int, open: Boolean, now: Long, onToggle: () -> Unit) {
    val gray = MaterialTheme.colorScheme.onSurfaceVariant
    val s = p.next
    RailRow(
        time = hm(p.at), timeColor = if (s?.live == true) okGreen() else MaterialTheme.colorScheme.onSurface, before = p.before, after = s,
        marker = {
            when {
                s == null -> Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(22.dp))
                p.before == null && s.walk -> Icon(painterResource(R.drawable.ic_walk), contentDescription = null, modifier = Modifier.size(22.dp))
                else -> StopDot(railColor(if (s.walk) p.before else s), 14.dp)
            }
        },
    ) {
        Text(name, fontWeight = FontWeight.Bold)
        if (s != null) Column(Modifier.padding(top = 4.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val wait = if (p.wait >= 30) stringResource(R.string.route_wait, mins(p.wait)) else null
            val length = stringResource(R.string.min_short, mins(s.seconds))
            val line = s.line
            if (line == null) {
                val walk = listOfNotNull(stringResource(R.string.route_walk_length, length), distance(s.metres), wait)
                Text(walk.joinToString(" · "), color = gray, style = MaterialTheme.typography.bodyMedium)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LineChip(line)
                    Text("→ ${s.head}", style = MaterialTheme.typography.bodyMedium)
                }
                Approaching(Dep(s.start, s.live, 0, s.trip, line.kind, line.sn, s.head, s.fromId), path = null, now)
                val stops = pluralStringResource(R.plurals.route_stops, s.stops.size + 1, s.stops.size + 1)
                val arrow = if (s.stops.isEmpty()) "" else if (open) " ▴" else " ▾"
                Text(
                    listOfNotNull(length, stops, wait).joinToString(" · ") + arrow, color = gray, style = MaterialTheme.typography.bodyMedium,
                    modifier = if (s.stops.isEmpty()) Modifier else Modifier.clickable(onClick = onToggle).padding(vertical = 6.dp),
                )
            }
        }
    }
}

/** A stop passed during a ride. */
@Composable
private fun StopRow(name: String, ride: Step) = RailRow(time = "", before = ride, after = ride, marker = { StopDot(railColor(ride), 9.dp) }) {
    Text(
        name, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
    )
}

/** A row with the time, the rail with a marker, and the content. */
@Composable
private fun RailRow(
    time: String, timeColor: Color = Color.Unspecified, before: Step?, after: Step?, marker: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val timeWidth = with(LocalDensity.current) { 46.sp.toDp() } // Grows with the font size
    val above = before?.let { it.walk to railColor(it) }
    val below = after?.let { it.walk to railColor(it) }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Text(time, color = timeColor, fontWeight = FontWeight.Bold, modifier = Modifier.width(timeWidth))
        Box(Modifier.width(28.dp).fillMaxHeight()) {
            Canvas(Modifier.fillMaxSize()) {
                val mid = MARK.toPx()
                above?.let { (walk, color) -> rail(color, walk, 0f, if (walk) mid - 12.dp.toPx() else mid) }
                below?.let { (walk, color) -> rail(color, walk, if (walk) mid + 15.dp.toPx() else mid, size.height) }
            }
            Box(Modifier.align(Alignment.TopCenter).height(MARK * 2), contentAlignment = Alignment.Center) { marker() }
        }
        Column(Modifier.weight(1f).padding(start = 10.dp)) { content() }
    }
}

/** Color of a step; gray for walks. */
@Composable
private fun railColor(s: Step?): Color =
    s?.line?.let { Color(stripColor(it)) } ?: MaterialTheme.colorScheme.outline

/** Distance, e.g. "350 m" or "1.2 km"; null if unknown. */
@Composable
private fun distance(metres: Int): String? = when {
    metres <= 0 -> null
    metres < 1000 -> stringResource(R.string.route_metres, maxOf(10, (metres / 10.0).roundToInt() * 10))
    else -> stringResource(R.string.route_km, String.format(androidx.compose.ui.platform.LocalConfiguration.current.locales[0], "%.1f", metres / 1000.0))
}
