package app.ontime.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ontime.R
import app.ontime.notify.reminders
import app.ontime.rules.Boarding
import app.ontime.rules.CardView
import app.ontime.rules.Catch
import app.ontime.rules.Favorite
import app.ontime.rules.Fresh
import app.ontime.rules.Leave
import app.ontime.rules.Line
import app.ontime.rules.LineId
import app.ontime.rules.LineTable
import app.ontime.rules.Stop
import app.ontime.rules.leaveFor
import app.ontime.rules.linesAlong
import app.ontime.sync.CardEdits
import app.ontime.text.countdown
import app.ontime.text.emptyText
import app.ontime.text.favDetail
import app.ontime.text.favTitle
import app.ontime.text.fromText
import app.ontime.text.hm
import app.ontime.text.laterText
import app.ontime.text.lineColors
import app.ontime.text.lineEdge
import app.ontime.text.minsTo
import app.ontime.text.staleText
import app.ontime.text.whereText

/** A card on the main screen, showing departures or, if [edit], its settings. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FavoriteCard(
    v: CardView, now: Long, edit: Boolean,
    onEdit: () -> Unit, dialogs: DialogModel, onRemind: (Leave, Boolean) -> Unit,
) {
    val ctx = LocalContext.current
    val mute = MaterialTheme.colorScheme.onSurfaceVariant
    val f = v.fav
    // Stripe in the colors of the lines; night buses use gray on dark backgrounds
    val dark = isSystemInDarkTheme()
    val stripe = f.lines.map { l -> Color((lineEdge(l.id).takeIf { dark } ?: lineColors(l.id).first).toInt()) }.distinct()
    Column(
        Modifier.drawBehind {
            val h = size.height / stripe.size
            stripe.forEachIndexed { i, c -> drawRect(c, topLeft = Offset(0f, i * h), size = Size(5.dp.toPx(), h)) }
        }.padding(start = 5.dp),
    ) {
        Row(Modifier.padding(start = 12.dp, top = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    f.lines.forEach { LineChip(it.id) }
                }
                Text(
                    favTitle(ctx, f), modifier = Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                )
                val sub = if (edit) listOf(favDetail(ctx, f)).filter { it.isNotBlank() } else whereText(ctx, v)
                if (sub.isNotEmpty()) Text(sub.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = mute)
            }
            IconButton(onClick = onEdit) {
                Icon(
                    painterResource(if (edit) R.drawable.ic_check else R.drawable.ic_edit),
                    contentDescription = stringResource(if (edit) R.string.action_done else R.string.edit_line),
                    tint = if (edit) MaterialTheme.colorScheme.primary else mute, modifier = Modifier.size(20.dp),
                )
            }
        }
        if (edit) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)) {
                Text(stringResource(R.string.card_lines), style = MaterialTheme.typography.bodyMedium)
                // Lines serving these stops, and those already selected
                val all = (f.lines + linesAlong(f.stops)).distinctBy { it.id }.sortedBy { l -> LineTable.lines.keys.indexOf(l.id) }
                LineChoice(all, f.lines.map { it.id }.toSet()) { l, on ->
                    if (on || f.lines.size > 1) CardEdits.setLine(ctx, f.id, l, if (on) f.stopsOf(l) else emptyList())
                }
            }
            FlowRow(Modifier.padding(4.dp)) {
                // Boarding stops by line
                f.lines.forEach { l ->
                    TextButton(onClick = { dialogs.card = f.id; dialogs.chooseStops(l, f) }) {
                        Text("${l.sn}: " + pluralStringResource(R.plurals.card_stops, l.at.size, l.at.size))
                    }
                }
                TextButton(onClick = { dialogs.card = f.id; dialogs.picking = true }) { Text(stringResource(R.string.card_add_line)) }
                WalkButtons(f, v.from) { dialogs.walkFor = it }
                TextButton(onClick = { CardEdits.remove(ctx, f.id) }) {
                    Text(stringResource(R.string.remove_line), color = MaterialTheme.colorScheme.error)
                }
            }
        } else {
            Alerts(v)
            Departures(v, now, onRemind)
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** Buttons for the walk times. With more than three stops, limited to those in use or with a time set. */
@Composable
fun WalkButtons(f: Favorite, from: List<Boarding>, onWalk: (Stop) -> Unit) {
    val now = from.map { it.id }
    f.stops.filter { f.stops.size <= 3 || it.walkMin != null || it.id in now }.forEach { s ->
        TextButton(onClick = { onWalk(s) }) {
            val time = s.walkMin?.let { stringResource(R.string.walk_min, it) } ?: stringResource(R.string.walk_time)
            Text(if (f.stops.size == 1) time else "${s.name}: $time")
        }
    }
}

/** Tiles to select lines; [on] are the selected ones. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LineChoice(all: List<Line>, on: Set<LineId>, onToggle: (Line, Boolean) -> Unit) {
    FlowRow(
        Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        all.forEach { l -> LineTile(l.id, l.id in on, Modifier.width(56.dp)) { onToggle(l, l.id !in on) } }
    }
}

/** The next departure in large type, followed by the later ones as rows or, if they do not differ, as text. */
@Composable
private fun Departures(v: CardView, now: Long, onRemind: (Leave, Boolean) -> Unit) {
    val ctx = LocalContext.current
    val mute = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp)) {
        v.stale?.let {
            Text(staleText(ctx, it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        if (v.empty != null) {
            Text(emptyText(ctx, v.empty), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 4.dp))
            return@Column
        }
        val dot = when (v.fresh) {
            Fresh.UNKNOWN -> mute
            Fresh.GOOD -> okGreen()
            Fresh.AGING -> warnYellow()
            Fresh.OLD -> TroliRed
        }

        /** Sets or cancels the reminder for a departure. */
        @Composable
        fun Bell(d: Catch) {
            val on = v.reminded(d)
            IconButton(onClick = { onRemind(leaveFor(v.fav, d, ctx.reminders.leadS), !on) }) {
                Icon(
                    painterResource(if (on) R.drawable.ic_bell else R.drawable.ic_bell_outline),
                    contentDescription = stringResource(if (on) R.string.remind_on else R.string.remind_off),
                    tint = if (on) MaterialTheme.colorScheme.primary else mute, modifier = Modifier.size(22.dp),
                )
            }
        }

        val first = v.next.first()
        val rest = v.next.drop(1).take(3)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (v.fav.lines.size > 1) {
                        LineChip(first.dep.line)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        "→ ${first.dep.head}", style = MaterialTheme.typography.bodyMedium, color = mute,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (v.several) first.from?.let { Text(fromText(ctx, it), style = MaterialTheme.typography.bodySmall, color = mute) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("● ", color = dot, fontSize = 16.sp)
                    Text(countdown(ctx, first.dep.t, now), fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 38.sp)
                }
                val leave = first.leaveAt?.let { at ->
                    val m = minsTo(at, now)
                    when {
                        m == 0L -> stringResource(R.string.hero_leave_now)
                        m < 60 -> stringResource(R.string.hero_leave_in, m.toInt())
                        else -> stringResource(R.string.hero_leave_at, hm(at))
                    }
                }
                val then = if (v.mixed) null else laterText(ctx, v, rest.take(2), now)
                if (leave != null || then != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    if (leave != null) Icon(
                        painterResource(R.drawable.ic_walk), contentDescription = null,
                        modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(listOfNotNull(leave, then).joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                }
            }
            Bell(first)
        }
        if (v.stale == null && !v.sample) Approaching(first.dep, v.path, now, Modifier.padding(top = 8.dp, end = 8.dp, bottom = 4.dp))
        if (v.mixed) rest.forEach { d ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                LineChip(d.dep.line)
                Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                    Text("→ ${d.dep.head}", style = MaterialTheme.typography.bodyMedium, color = mute, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (v.several) d.from?.let {
                        Text(fromText(ctx, it), style = MaterialTheme.typography.bodySmall, color = mute, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text(countdown(ctx, d.dep.t, now), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Bell(d)
            }
        }
    }
}
