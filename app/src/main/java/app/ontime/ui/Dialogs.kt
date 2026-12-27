package app.ontime.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.ontime.R
import app.ontime.data.store
import app.ontime.rules.Favorite
import app.ontime.rules.Kind
import app.ontime.rules.Line
import app.ontime.rules.LineId
import app.ontime.rules.LineTable
import app.ontime.rules.Stop
import app.ontime.rules.linesAlong
import app.ontime.sync.CardEdits
import app.ontime.text.lineColors
import app.ontime.text.lineEdge
import app.ontime.text.lineLabel
import app.ontime.text.linesOf

private class PickGroup(@StringRes val label: Int, val lines: List<LineId>)

private fun pickGroups() =
    listOf(
        PickGroup(R.string.group_metro, linesOf(Kind.SUBWAY)),
        PickGroup(R.string.group_trams, linesOf(Kind.TRAM)),
        PickGroup(R.string.group_trolleybuses, linesOf(Kind.TROLLEYBUS)),
        PickGroup(R.string.group_buses, linesOf(Kind.BUS, night = false)),
        PickGroup(R.string.group_night, linesOf(Kind.BUS, night = true)),
    )


/**
 * Line selection. Uses a lazy grid, as composing all lines at once is slow.
 *
 * Lines already on a card are ticked; selecting one opens [StopDialog].
 */
@Composable
fun LinePicker(favs: List<Favorite>, onPick: (Line) -> Unit, onDone: () -> Unit) {
    var find by rememberSaveable { mutableStateOf("") }
    val chosen = remember(favs) { favs.flatMap { it.lines }.map { it.id }.toSet() }
    val q = find.trim().uppercase()
    val all = remember { pickGroups() }
    val groups = remember(q) {
        all.map { g -> g to (if (q.isEmpty()) g.lines else g.lines.filter { it.sn.uppercase().startsWith(q) }) }
            .filter { it.second.isNotEmpty() }
    }
    AlertDialog(
        onDismissRequest = onDone,
        confirmButton = { TextButton(onClick = onDone) { Text(stringResource(R.string.action_done)) } },
        title = { Text(stringResource(R.string.picker_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = find, onValueChange = { find = it }, singleLine = true,
                    label = { Text(stringResource(R.string.picker_find)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (groups.isEmpty()) Text(stringResource(R.string.picker_none), modifier = Modifier.padding(top = 12.dp))
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(56.dp),
                    modifier = Modifier.heightIn(max = 420.dp).padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    groups.forEach { (g, list) ->
                        item(key = "h:${g.label}", span = { GridItemSpan(maxLineSpan) }) {
                            Text(stringResource(g.label), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                        }
                        gridItems(list, key = { "${g.label}:$it" }) { id ->
                            LineTile(id, id in chosen, Modifier.fillMaxWidth()) { onPick(Line(id, LineTable[id]?.route ?: "")) }
                        }
                    }
                }
            }
        },
    )
}

/** Tile with a line number, outlined and ticked if selected. */
@Composable
fun LineTile(line: LineId, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val (bg, fg) = lineColors(line)
    val shape = RoundedCornerShape(8.dp)
    val edge = lineEdge(line)
    Box(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .alpha(if (on) 1f else 0.75f)
                .clip(shape)
                .background(Color(bg))
                .then(
                    if (on) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, shape)
                    else if (edge != null) Modifier.border(1.dp, Color(edge), shape)
                    else Modifier,
                )
                .toggleable(value = on, role = Role.Checkbox) { onClick() },
            contentAlignment = Alignment.Center,
        ) {
            Text(line.sn, fontWeight = FontWeight.Bold, color = Color(fg), maxLines = 1)
        }
        if (on) Icon(
            painterResource(R.drawable.ic_check), contentDescription = null, tint = Color(0xFF1E1E1E),
            modifier = Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp).size(18.dp)
                .background(Color(0xFF98C421), CircleShape).padding(2.dp),
        )
    }
}

/** Sets the walk to a stop; empty uses the estimate. */
@Composable
fun WalkDialog(stop: Stop, onSave: (Int?) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(stop.walkMin?.toString() ?: "") }
    val min = text.trim().toIntOrNull()
    val ok = text.isBlank() || (min != null && min in 1..60)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.walk_title, stop.name)) },
        text = {
            Column {
                Text(
                    stringResource(R.string.walk_desc),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.heightIn(min = 12.dp))
                OutlinedTextField(
                    value = text, onValueChange = { v -> text = v.filter { it.isDigit() }.take(2) },
                    singleLine = true, label = { Text(stringResource(R.string.walk_minutes)) },
                    isError = !ok, supportingText = { if (!ok) Text(stringResource(R.string.walk_range)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (ok) onSave(min) }),
                )
            }
        },
        confirmButton = { TextButton(enabled = ok, onClick = { onSave(min) }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Normalizes text for searching: lower case without accents. */
private fun fold(s: String) =
    java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

/**
 * Stop selection for a line, by direction, with a search field. Changes are applied on confirmation.
 *
 * Without a [card], each direction with ticked stops becomes a new card. With a [card], the stops of the line on
 * it are changed. A card is limited to one direction, as the platforms of opposite directions are too close to be
 * told apart by position.
 */
@Composable
fun StopDialog(d: StopChoice, onCancel: () -> Unit, onAdd: (List<Favorite>) -> Unit, onStops: (List<Stop>) -> Unit) {
    val ctx = LocalContext.current
    val line = d.line
    val card = d.card
    val key = stored { it.choices.key }
    LaunchedEffect(d, key) { d.load(ctx, key) }
    val any = d.ticked.values.any { it.isNotEmpty() }
    val f = fold(d.find.trim())
    val shown = d.dirs.orEmpty()
        .map { dir -> dir to dir.stops.filter { f.isEmpty() || fold(it.name).contains(f) } }
        .filter { it.second.isNotEmpty() }

    AlertDialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(dismissOnClickOutside = false), // Prevents accidental loss of the selection
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) } },
        confirmButton = {
            TextButton(enabled = any, onClick = {
                if (card != null) onStops(d.stops()) else onAdd(d.newCards())
            }) { Text(stringResource(R.string.action_done)) }
        },
        title = {
            Text(stringResource(R.string.stop_where, lineLabel(ctx, line.id)))
        },
        text = {
            Column {
                OutlinedTextField(
                    value = d.find, onValueChange = { d.find = it }, singleLine = true,
                    label = { Text(stringResource(R.string.stop_name)) },
                    placeholder = { Text(stringResource(R.string.stop_type_hint)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )
                when {
                    d.error != null -> Text(d.error.orEmpty(), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
                    d.dirs == null -> {
                        Text(stringResource(R.string.stop_loading), modifier = Modifier.padding(top = 8.dp))
                        LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
                    }
                    shown.isEmpty() -> Text(
                        stringResource(R.string.stop_none, lineLabel(ctx, line.id), d.find.trim()),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                LazyColumn(Modifier.heightIn(max = 400.dp).padding(top = 4.dp)) {
                    shown.forEach { (dir, list) ->
                        val on = d.ticked[dir.head].orEmpty()
                        val stops = d.stopsIn(dir)
                        val along = if (card == null) linesAlong(stops).filter { it.id != line.id } else emptyList()
                        item(key = "h:" + dir.head) {
                            Text(
                                "→ " + dir.head, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                            )
                            // Selects all stops of the direction
                            if (f.isEmpty() && dir.stops.size > 1) {
                                val all = on.size == dir.stops.size
                                TickRow(stringResource(R.string.stop_all, dir.stops.size), null, all) {
                                    d.tick(dir, if (all) emptySet() else dir.stops.map { it.id }.toSet())
                                }
                                HorizontalDivider()
                            }
                            if (on.size > 1) {
                                if (!ctx.store.choices.useLocation) Text(
                                    stringResource(R.string.stop_loc_hint), style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                                )
                                OtherLines(R.string.stop_lines_along, along, d.others[dir.head].orEmpty()) { d.others += dir.head to it }
                            }
                        }
                        items(list, key = { dir.head + ":" + it.id }) { s ->
                            val added = s.id in on
                            // The direction distinguishes platforms with the same name
                            TickRow(s.name, "→ " + dir.head, added) { d.tick(dir, if (added) on - s.id else on + s.id) }
                            if (added && on.size == 1) {
                                OtherLines(R.string.stop_lines, along, d.others[dir.head].orEmpty()) { d.others += dir.head to it }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun TickRow(text: String, detail: String?, on: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = on, role = Role.Checkbox) { onClick() }.padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(text, fontWeight = FontWeight.Medium)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Checkbox(checked = on, onCheckedChange = null)
    }
}

/** Selection of further lines serving the ticked stops; [on] are the selected ones. */
@Composable
private fun OtherLines(@StringRes label: Int, lines: List<Line>, on: Set<LineId>, onChange: (Set<LineId>) -> Unit) {
    if (lines.isEmpty()) return
    Column(Modifier.padding(horizontal = 4.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LineChoice(lines, on) { l, add -> onChange(if (add) on + l.id else on - l.id) }
    }
}

/** The line, stop and walk dialogs that are open. */
@Composable
fun LineDialogs(d: DialogModel, favs: List<Favorite>) {
    val ctx = LocalContext.current
    val card = d.card?.let { id -> favs.firstOrNull { it.id == id } }
    val stops = d.stops
    if (stops != null) StopDialog(
        stops,
        onCancel = { if (d.picking) d.stops = null else d.close() },
        onAdd = {
            CardEdits.add(ctx, it)
            d.stops = null
        },
        onStops = {
            stops.card?.let { c -> CardEdits.setLine(ctx, c.id, stops.line, it) }
            d.close()
        },
    )
    else if (d.picking) LinePicker(if (d.card == null) favs else listOfNotNull(card), onPick = { d.chooseStops(it, card) }, onDone = { d.close() })
    d.walkFor?.let { s ->
        WalkDialog(s, onSave = { min ->
            CardEdits.setWalk(ctx, s.id, min)
            d.walkFor = null
        }, onDismiss = { d.walkFor = null })
    }
}
