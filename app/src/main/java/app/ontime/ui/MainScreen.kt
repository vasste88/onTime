package app.ontime.ui

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import app.ontime.R
import app.ontime.RouteActivity
import app.ontime.SettingsActivity
import app.ontime.data.Where
import app.ontime.data.store
import app.ontime.rules.Board
import app.ontime.rules.Fresh
import app.ontime.rules.cardView
import app.ontime.rules.freshness
import app.ontime.rules.nextLeave
import app.ontime.rules.nextOf
import app.ontime.text.hm

/** The user's cards with their departures, the buttons of the places and the next time to leave. */
@Composable
fun MainScreen(model: MainModel, dialogs: DialogModel) {
    val ctx = LocalContext.current
    val hasKey = stored { it.choices.key }.isNotBlank()
    val saved = stored { it.cards }
    LaunchedEffect(saved) { model.dropped() }
    val favs = model.dragged ?: saved
    val boards = stored { it.known.boards }
    val filter = stored { it.choices.alertFilter }
    val locationOn = stored { it.choices.useLocation } && onReturn { Where.hasPermission(it) }
    val now = rememberNow()
    LaunchedEffect(now) { model.syncIfDue() }
    val reminder = activeReminder(now)
    val remind = rememberRemind()

    /** Id of the card being edited. */
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val before = if (hasKey) 1 else 2 // Items above the cards
    val top = WindowInsets.statusBars.getTop(LocalDensity.current)
    // Scrolls to the card of the header, below the status bar
    LaunchedEffect(model.focus, favs) {
        val i = favs.indexOfFirst { it.id == model.focus }
        if (i < 0) return@LaunchedEffect
        listState.animateScrollToItem(before + i, -top - 24)
        model.focus = null
    }
    // Reordering applies to cards only, not to the title and notes
    val reorder = rememberReorderableLazyListState(listState) { from, to -> model.drag(from.key, to.key) }

    val headCard = stored { it.choices.headCard }
    val chosen = nextOf(headCard, favs, boards, now, reminder)
    val scope = rememberCoroutineScope()
    /** Shows a card in the header, or if it already is, the one to leave for first. */
    fun choose(id: String) {
        ctx.store.choices.headCard = id.takeIf { it != headCard }
        scope.launch { listState.animateScrollToItem(0) }
    }

    PanelList(listState, model.refreshing, onRefresh = model::refresh) { status ->
        item {
            Column {
                MainHeader(
                    chosen ?: nextLeave(favs, boards, now, reminder), chosen != null, now, status, reminder, remind,
                    onOpen = { model.focus = it.fav.id },
                    onAuto = { ctx.store.choices.headCard = null },
                    onSettings = { ctx.startActivity(Intent(ctx, SettingsActivity::class.java)) },
                )
                SectionTitle(stringResource(R.string.places_title), Modifier.padding(start = 16.dp, top = 16.dp))
                PlaceButtons { ctx.startActivity(RouteActivity.intent(ctx, it)) }
                if (favs.isNotEmpty()) CardsTitle(
                    favs.mapNotNull { boards[it.id] }.filter { !it.sample }, now, onSync = model::refresh, onAdd = { dialogs.picking = true },
                )
            }
        }
        if (!hasKey) item {
            Text(stringResource(R.string.main_no_key), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
        }
        if (favs.isEmpty()) item { FirstStop(hasKey) { dialogs.picking = true } }
        items(favs, key = { it.id }) { f ->
            ReorderableItem(reorder, key = f.id) { dragging ->
                DraggableCard(dragging, f.id == headCard, onDrop = model::drop) {
                    FavoriteCard(
                        cardView(f, boards[f.id], now, reminder, locationOn, filter = filter), now, edit = editing == f.id,
                        onEdit = { editing = if (editing == f.id) null else f.id },
                        dialogs = dialogs,
                        onRemind = { l, on ->
                            // The header shows the departure with the new reminder instead of another chosen card
                            if (on && headCard != f.id) ctx.store.choices.headCard = null
                            remind(l, on)
                        },
                        onChoose = { choose(f.id) },
                    )
                }
            }
        }
    }

    LineDialogs(dialogs, favs)
}

@Composable
internal fun SectionTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = modifier)

/** Title of the cards with the age of the times, which syncs on a tap, and the button to add a stop. */
@Composable
private fun CardsTitle(boards: List<Board>, now: Long, onSync: () -> Unit, onAdd: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        SectionTitle(stringResource(R.string.cards_title))
        boards.minByOrNull { it.updated }?.let { oldest ->
            val fresh = boards.maxOf { freshness(it, now) }
            val color = freshColor(fresh)
            Row(
                Modifier.padding(start = 4.dp).clip(CircleShape)
                    .clickable(onClickLabel = stringResource(R.string.action_sync_now), role = Role.Button, onClick = onSync)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(Modifier.size(8.dp).background(color, CircleShape))
                Text(
                    if (fresh == Fresh.GOOD) stringResource(R.string.fresh_good) else stringResource(R.string.fresh_old, hm(oldest.updated)),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onAdd) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.add_line), modifier = Modifier.padding(start = 4.dp))
        }
    }
}

/** Shown instead of the cards until the first one is added. */
@Composable
private fun FirstStop(hasKey: Boolean, onAdd: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = CardShape) {
        Image(
            painterResource(R.drawable.ob_img_lines), contentDescription = null, contentScale = ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth(),
        )
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.main_no_lines), style = MaterialTheme.typography.bodyLarge)
            Button(onClick = onAdd) { Text(stringResource(R.string.add_line)) }
            if (!hasKey) Text(
                stringResource(R.string.stop_needs_key), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

internal val CardShape = RoundedCornerShape(22.dp)

/** A card that is moved by a long press; outlined if it is [chosen] for the header. */
@Composable
private fun ReorderableCollectionItemScope.DraggableCard(
    dragging: Boolean, chosen: Boolean, onDrop: () -> Unit, content: @Composable () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).longPressDraggableHandle(
            onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
            onDragStopped = onDrop,
        ),
        shape = CardShape,
        border = if (chosen) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = if (dragging) 8.dp else 1.dp),
    ) { content() }
}
