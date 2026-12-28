package app.ontime.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.launch
import app.ontime.R
import app.ontime.data.Where
import app.ontime.data.store
import app.ontime.home.updatePlaces
import app.ontime.notify.reminders
import app.ontime.rules.Journey
import app.ontime.rules.Place
import app.ontime.rules.inOrder
import app.ontime.rules.leaveFor
import app.ontime.rules.remindedBy
import app.ontime.text.hm
import app.ontime.text.placeIcon
import app.ontime.text.placeName

/**
 * Routes from the current position to a place: one in the panel and in detail, the others in short. If the place does not
 * exist yet, the form to set it up.
 */
@Composable
fun RouteScreen(placeId: String, model: RouteModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val place = stored { it.choices.place(placeId) }
    var editing by rememberSaveable { mutableStateOf(false) }
    val locationOn = stored { it.choices.useLocation } && onReturn { Where.hasPermission(it) }
    val key = stored { it.choices.key }
    val now = rememberNow()
    val reminder = activeReminder(now)
    val remind = rememberRemind()

    LifecycleResumeEffect(place, locationOn, key) {
        if (place != null && locationOn && key.isNotBlank()) model.show(place, key)
        onPauseOrDispose { }
    }

    val form = place == null || editing
    BackHandler(enabled = place != null && editing) { editing = false }

    val ways = (model.plan as? Plan.Ready)?.ways?.inOrder(now).orEmpty().takeIf { !form && locationOn }.orEmpty()
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    // The selected route, otherwise the one with the reminder, otherwise the earliest
    val shown = ways.firstOrNull { it.id == chosen } ?: ways.firstOrNull { it.remindedBy(reminder) } ?: ways.firstOrNull()
    /** Sets or cancels the reminder of a route; null if it has no ride to follow. */
    fun reminding(j: Journey): (() -> Unit)? = leaveFor(j, ctx.reminders.leadS)?.let { l ->
        {
            val on = !j.remindedBy(reminder)
            if (on && chosen != j.id) chosen = null // The panel shows the route with the new reminder
            remind(l, on)
        }
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    PanelList(listState, model.refreshing, onRefresh = { if (place != null && !form && locationOn) model.planAgain(place, key) }) { status ->
        item {
            Panel(status) {
                PlaceTitle(
                    if (place == null && placeId != Place.HOME) stringResource(R.string.place_new) else placeName(ctx, place), placeIcon(place),
                    onBack = { if (place != null && editing) editing = false else onBack() }, onEdit = { editing = true }.takeIf { !form },
                )
                if (!form) Text(
                    place.address, color = PanelSoft, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 12.dp, bottom = 8.dp),
                )
                if (shown != null) LeaveTime(shown.leave, now, on = shown.remindedBy(reminder), onRemind = reminding(shown)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(times(shown), color = Color.White, style = MaterialTheme.typography.bodyLarge)
                        StepRow(shown, PanelSoft)
                    }
                }
            }
        }
        if (place == null || editing) {
            item {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    PlaceForm(
                        placeId, place, onCancel = { if (place != null) editing = false else onBack() },
                        onRemove = if (place != null && placeId != Place.HOME) ({
                            onBack()
                            ctx.store.choices.removePlace(placeId)
                            updatePlaces(ctx)
                        }) else null,
                    ) { editing = false }
                }
            }
            return@PanelList
        }
        fun note(content: @Composable ColumnScope.() -> Unit) = item {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
        }
        if (key.isBlank()) return@PanelList note { Text(stringResource(R.string.main_no_key), color = MaterialTheme.colorScheme.error) }
        if (!locationOn) return@PanelList note {
            Text(stringResource(R.string.route_needs_location))
            LocationSteps(on = stored { it.choices.useLocation }, onTurnOn = { Where.use(ctx, true) }, prominent = true)
        }
        val plan = model.plan
        if (shown == null) return@PanelList note {
            when (plan) {
                Plan.Loading -> {
                    Text(stringResource(R.string.route_loading))
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                is Plan.Failed -> Text(plan.why, color = MaterialTheme.colorScheme.error)
                is Plan.Ready -> Text(stringResource(R.string.route_none))
            }
            if (plan != Plan.Loading) OutlinedButton(onClick = { model.planAgain(place, key) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.route_again))
            }
        }
        item {
            RouteCard { Column(Modifier.padding(16.dp)) { Timeline(shown, placeName(ctx, place), placeIcon(place), now) } }
        }
        val others = ways.filter { it != shown }
        if (others.isNotEmpty()) item { SectionTitle(stringResource(R.string.route_others), Modifier.padding(start = 16.dp, top = 8.dp)) }
        items(others) { j ->
            OtherRoute(j, now, j.remindedBy(reminder), reminding(j)) {
                chosen = j.id
                scope.launch { listState.animateScrollToItem(0) }
            }
        }
    }
}

/** Identifies a route by its trips, so that a selected one is found again after planning anew. */
private val Journey.id get() = rides.joinToString("|") { it.trip.ifEmpty { "${it.line} ${it.start}" } }

/** The back arrow, the icon and name of the place, and the button to change it if [onEdit] is not null. */
@Composable
private fun PlaceTitle(name: String, @DrawableRes icon: Int, onBack: () -> Unit, onEdit: (() -> Unit)?) = Row(verticalAlignment = Alignment.CenterVertically) {
    // Aligns the arrow, not the edge of its button, with the text below
    IconButton(onClick = onBack, modifier = Modifier.offset(x = (-12).dp)) {
        Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.action_back), tint = Color.White)
    }
    Icon(painterResource(icon), contentDescription = null, tint = Color.White, modifier = Modifier.offset(x = (-8).dp).size(24.dp))
    Text(
        name, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.weight(1f).padding(top = 10.dp, bottom = 10.dp),
    )
    if (onEdit != null) IconButton(onClick = onEdit) {
        Icon(painterResource(R.drawable.ic_settings), contentDescription = stringResource(R.string.place_change), tint = Color.White)
    }
}

@Composable
private fun RouteCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Card(
    modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = CardShape, elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    content = content,
)

/** Another route in short; a tap shows it in the panel, and a tap on the time to leave sets its reminder. */
@Composable
private fun OtherRoute(j: Journey, now: Long, reminded: Boolean, onRemind: (() -> Unit)?, onChoose: () -> Unit) = RouteCard {
    Column(
        Modifier.fillMaxWidth().clickable(onClickLabel = stringResource(R.string.head_choose), onClick = onChoose).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(times(j), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (onRemind != null) LeaveTag(j.leave, now, reminded, onRemind)
        }
        StepRow(j, MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Times and length of a route, e.g. "12:27 → 12:52 · 25 perc". */
@Composable
private fun times(j: Journey) = "${hm(j.leave)} → ${hm(j.arrive)} · " + stringResource(R.string.min_short, mins(j.arrive - j.leave))

/** The lines and walks of a route in order; [soft] is the color of the walks. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepRow(j: Journey, soft: Color) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    j.steps.forEachIndexed { i, s ->
        if (i > 0) Text("›", color = soft, modifier = Modifier.align(Alignment.CenterVertically))
        if (s.line == null) Row(Modifier.align(Alignment.CenterVertically), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_walk), contentDescription = stringResource(R.string.route_walk), tint = soft, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.min_short, mins(s.seconds)), color = soft, style = MaterialTheme.typography.bodyMedium)
        } else LineChip(s.line)
    }
}
