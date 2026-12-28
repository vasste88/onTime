package app.ontime.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import app.ontime.text.minsTo
import app.ontime.text.staleText
import app.ontime.text.whereText

/** A card on the main screen, showing departures or, if [edit], its settings. [onChoose] shows it in the header. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FavoriteCard(
    v: CardView, now: Long, edit: Boolean,
    onEdit: () -> Unit, dialogs: DialogModel, onRemind: (Leave, Boolean) -> Unit, onChoose: () -> Unit,
) {
    val ctx = LocalContext.current
    val mute = MaterialTheme.colorScheme.onSurfaceVariant

    /** Sets or cancels the reminder for a departure. */
    fun remind(d: Catch) = onRemind(leaveFor(v.fav, d, ctx.reminders.leadS), !v.reminded(d))
    val f = v.fav
    Column(Modifier.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // A tap on the title opens the settings of the card
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                    .clickable(onClickLabel = stringResource(if (edit) R.string.action_done else R.string.edit_line), onClick = onEdit)
                    .padding(start = 16.dp, top = 8.dp, bottom = 6.dp),
            ) {
                val several = f.lines.size > 2
                if (several) FlowRow(
                    Modifier.padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
                ) { f.lines.forEach { LineChip(it.id) } }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!several) f.lines.forEach { LineChip(it.id) }
                    Column(Modifier.padding(start = if (several) 0.dp else 4.dp)) {
                        Text(favTitle(ctx, f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        val sub = if (edit) listOf(favDetail(ctx, f)).filter { it.isNotBlank() } else whereText(ctx, v)
                        if (sub.isNotEmpty()) Text(sub.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = mute)
                    }
                }
            }
            if (edit) IconButton(onClick = onEdit) {
                Icon(
                    painterResource(R.drawable.ic_check), contentDescription = stringResource(R.string.action_done),
                    tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp),
                )
            } else if (v.empty == null) v.next.firstOrNull()?.let { d ->
                val on = v.reminded(d)
                IconButton(onClick = { remind(d) }) {
                    Icon(
                        painterResource(if (on) R.drawable.ic_bell else R.drawable.ic_bell_outline),
                        contentDescription = stringResource(if (on) R.string.remind_on else R.string.remind_off),
                        tint = if (on) MaterialTheme.colorScheme.primary else mute, modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
        if (edit) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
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
            Departures(v, now, ::remind, onChoose)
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

/** The next departure in large type with its vehicle, followed by the later ones as tags. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Departures(v: CardView, now: Long, onRemind: (Catch) -> Unit, onChoose: () -> Unit) {
    val ctx = LocalContext.current
    val mute = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
        v.stale?.let {
            Text(staleText(ctx, it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        if (v.empty != null) {
            Text(emptyText(ctx, v.empty), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 4.dp))
            return@Column
        }
        val first = v.next.first()
        val several = v.fav.lines.size > 1
        Column(
            Modifier.clip(RoundedCornerShape(12.dp))
                .then(if (v.sample) Modifier else Modifier.clickable(onClickLabel = stringResource(R.string.head_choose), onClick = onChoose)),
        ) {
            // Not repeated if the title already names the destination
            if (several || favTitle(ctx, v.fav) != "→ ${first.dep.head}") Row(
                Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (several) LineChip(first.dep.line)
                Text(
                    "→ ${first.dep.head}", style = MaterialTheme.typography.bodyMedium, color = mute,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (v.several) first.from?.let { Text(fromText(ctx, it), style = MaterialTheme.typography.bodySmall, color = mute) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).background(freshColor(v.fresh), CircleShape))
                Text(
                    countdown(ctx, first.dep.t, now), color = timeColor(v, first), fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 44.sp,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                )
                first.leaveAt?.let { LeaveTag(it, now, v.reminded(first)) { onRemind(first) } }
            }
        }
        if (v.stale == null && !v.sample) Approaching(first.dep, v.path, now, Modifier.padding(top = 6.dp))
        val rest = v.next.drop(1).take(3)
        if (rest.isNotEmpty()) FlowRow(
            Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { rest.forEach { d -> LaterTag(v, d, first, now) { onRemind(d) } } }
    }
}

/** Color of the next departure, as in the widget: green is live, red is delayed. */
@Composable
private fun timeColor(v: CardView, d: Catch) = when {
    v.stale != null || !d.dep.live -> MaterialTheme.colorScheme.onSurface
    d.dep.delay > 60 -> TroliRed
    else -> okGreen()
}

/** The time to leave for a departure; a tap sets or cancels its reminder. */
@Composable
internal fun LeaveTag(at: Long, now: Long, on: Boolean, onClick: () -> Unit) {
    val m = minsTo(at, now)
    ReminderTag(on, onClick) { ink ->
        Text(
            when {
                m == 0L -> stringResource(R.string.hero_leave_now)
                m < 60 -> stringResource(R.string.hero_leave_in, m.toInt())
                else -> stringResource(R.string.hero_leave_at, hm(at))
            },
            color = ink, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** A tag that sets a reminder or, if it is [on], cancels it. [content] receives the color of the text. */
@Composable
private fun ReminderTag(on: Boolean, onClick: () -> Unit, content: @Composable RowScope.(Color) -> Unit) {
    val color = MaterialTheme.colorScheme.primary
    val ink = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.clip(RoundedCornerShape(14.dp))
            .background(if (on) color else color.copy(alpha = 0.08f))
            .clickable(onClickLabel = stringResource(if (on) R.string.remind_cancel else R.string.remind_off), role = Role.Button, onClick = onClick)
            .heightIn(min = 40.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (on) Icon(
            painterResource(R.drawable.ic_bell), contentDescription = stringResource(R.string.remind_on), tint = ink, modifier = Modifier.size(16.dp),
        )
        content(ink)
    }
}

/** A later departure; a tap sets or cancels its reminder. Its destination and stop are shown if they differ from [first]. */
@Composable
private fun LaterTag(v: CardView, d: Catch, first: Catch, now: Long, onClick: () -> Unit) {
    ReminderTag(v.reminded(d), onClick) { ink ->
        if (v.fav.lines.size > 1) LineChip(d.dep.line)
        Text(countdown(LocalContext.current, d.dep.t, now), color = ink, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
        val other = listOfNotNull(
            d.dep.head.takeIf { it != first.dep.head }?.let { "→ $it" },
            d.from?.name?.takeIf { it != first.from?.name },
        )
        if (other.isNotEmpty()) Text(
            other.joinToString(" · "), color = ink.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}
