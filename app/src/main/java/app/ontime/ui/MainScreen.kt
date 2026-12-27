package app.ontime.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import sh.calvin.reorderable.ReorderableCollectionItemScope
import app.ontime.R
import app.ontime.RouteActivity
import app.ontime.SettingsActivity
import app.ontime.data.Where
import app.ontime.data.store
import app.ontime.notify.canExact
import app.ontime.notify.canNotify
import app.ontime.notify.exactSettings
import app.ontime.rules.Leave
import app.ontime.rules.cardView
import app.ontime.rules.nextLeave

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
    // Active reminder, if its departure has not left
    val reminder = stored { it.reminder }?.takeIf { it.t > now - 60 }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun remind(l: Leave, on: Boolean) {
        model.remind(l, on)
        if (on && !canNotify(ctx) && Build.VERSION.SDK_INT >= 33) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    if (reminder != null) ExactAlarmDialog()

    /** Id of the card being edited. */
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val before = if (hasKey) 1 else 2 // Items above the cards
    // Scrolls to the card opened by a shortcut
    LaunchedEffect(model.focus, favs) {
        val i = favs.indexOfFirst { it.id == model.focus }
        if (i < 0) return@LaunchedEffect
        listState.animateScrollToItem(before + i)
        model.focus = null
    }
    // Reordering applies to cards only, not to the title and notes
    val reorder = rememberReorderableLazyListState(listState) { from, to -> model.drag(from.key, to.key) }

    Scaffold { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column {
                    TitleRow(onSync = model::syncNow)
                    PlaceButtons { ctx.startActivity(RouteActivity.intent(ctx, it)) }
                    // Earliest leave time among all cards
                    nextLeave(favs, boards, now)?.let { n -> LeaveStrip(n, now, reminder, ::remind) { model.focus = n.fav.id } }
                }
            }
            if (!hasKey) item { Text(stringResource(R.string.main_no_key), color = MaterialTheme.colorScheme.error) }
            if (favs.isEmpty()) item { Text(stringResource(R.string.main_no_lines)) }
            items(favs, key = { it.id }) { f ->
                ReorderableItem(reorder, key = f.id) { dragging ->
                    DraggableCard(dragging, onDrop = model::drop) {
                        FavoriteCard(
                            cardView(f, boards[f.id], now, reminder, locationOn, filter = filter), now, edit = editing == f.id,
                            onEdit = { editing = if (editing == f.id) null else f.id },
                            dialogs = dialogs, onRemind = ::remind,
                        )
                    }
                }
            }
            item { AddButton(onClick = { dialogs.picking = true }) }
            if (!hasKey) item {
                Text(
                    stringResource(R.string.stop_needs_key),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    LineDialogs(dialogs, favs)
}

@Composable
private fun TitleRow(onSync: () -> Unit) {
    val ctx = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = { ctx.startActivity(Intent(ctx, SettingsActivity::class.java)) }) { Text(stringResource(R.string.action_settings)) }
        TextButton(onClick = onSync) { Text(stringResource(R.string.action_sync_now)) }
    }
}

/** A card that is moved by a long press. */
@Composable
private fun ReorderableCollectionItemScope.DraggableCard(dragging: Boolean, onDrop: () -> Unit, content: @Composable () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Card(
        Modifier.fillMaxWidth().longPressDraggableHandle(
            onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
            onDragStopped = onDrop,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (dragging) 8.dp else 0.dp),
    ) { content() }
}

@Composable
private fun AddButton(onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.add_line))
    }
}

/** Explains the exact alarm permission once, when the first reminder is set. */
@Composable
private fun ExactAlarmDialog() {
    val ctx = LocalContext.current
    if (stored { it.exactAsked } || onReturn { canExact(it) }) return
    val close = { ctx.store.exactAsked = true }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.exact_title)) },
        text = { Text(stringResource(R.string.exact_text)) },
        confirmButton = {
            TextButton(onClick = { close(); ctx.startActivity(exactSettings(ctx)) }) { Text(stringResource(R.string.exact_allow)) }
        },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.exact_later)) } },
    )
}
