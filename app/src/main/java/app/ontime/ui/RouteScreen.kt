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
import app.ontime.rules.chosenAfterReminder
import app.ontime.rules.id
import app.ontime.rules.inOrder
import app.ontime.rules.leaveFor
import app.ontime.rules.panelRoute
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
    val close = { if (place != null && editing) editing = false else onBack() }
    BackHandler(enabled = place != null && editing) { editing = false }

    val ways = (model.plan as? Plan.Ready)?.ways.takeIf { !form && locationOn }.orEmpty().inOrder(now)
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = ways.panelRoute(chosen, reminder)
    /** Sets or cancels the reminder of a route; null if it has no ride to follow. */
    fun reminding(j: Journey): (() -> Unit)? = leaveFor(j, ctx.reminders.leadS)?.let { l ->
        {
            val on = !j.remindedBy(reminder)
            chosen = chosenAfterReminder(chosen, j.id, on)
            remind(l, on)
        }
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    PanelList(listState, model.refreshing, onRefresh = { if (place != null && !form && locationOn) model.planAgain(place, key) }) { status ->
        item {
            Panel(status) {
                val name = if (place == null && placeId != Place.HOME) stringResource(R.string.place_new) else placeName(ctx, place)
                PlaceTitle(name, placeIcon(place), onBack = close, onEdit = { editing = true }.takeIf { !form })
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
        when {
            place == null || editing -> item { EditPlace(placeId, place, onCancel = close, onRemoved = onBack) { editing = false } }
            shown == null -> item { NoRoute(model.plan, key.isNotBlank(), locationOn) { model.planAgain(place, key) } }
            else -> {
                item { RouteCard { Column(Modifier.padding(16.dp)) { Timeline(shown, placeName(ctx, place), placeIcon(place), now) } } }
                val others = ways - shown
                if (others.isNotEmpty()) item { SectionTitle(stringResource(R.string.route_others), Modifier.padding(start = 16.dp, top = 8.dp)) }
                items(others) { j ->
                    OtherRoute(j, now, j.remindedBy(reminder), reminding(j)) {
                        chosen = j.id
                        scope.launch { listState.animateScrollToItem(0) }
                    }
                }
            }
        }
    }
}

/** The form to add or change the place; [onRemoved] is called before it is deleted. */
@Composable
private fun EditPlace(placeId: String, place: Place?, onCancel: () -> Unit, onRemoved: () -> Unit, onSaved: () -> Unit) {
    val ctx = LocalContext.current
    val remove = {
        onRemoved()
        ctx.store.choices.removePlace(placeId)
        updatePlaces(ctx)
    }
    Column(Modifier.padding(horizontal = 16.dp)) {
        PlaceForm(placeId, place, onCancel, onRemove = remove.takeIf { place != null && placeId != Place.HOME }, onSaved)
    }
}

/** What is missing for a route, the progress of planning, or why there is no route. */
@Composable
private fun NoRoute(plan: Plan, hasKey: Boolean, locationOn: Boolean, onAgain: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            !hasKey -> Text(stringResource(R.string.main_no_key), color = MaterialTheme.colorScheme.error)
            !locationOn -> {
                Text(stringResource(R.string.route_needs_location))
                LocationSteps(on = stored { it.choices.useLocation }, onTurnOn = { Where.use(ctx, true) }, prominent = true)
            }
            plan == Plan.Loading -> {
                Text(stringResource(R.string.route_loading))
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            else -> {
                if (plan is Plan.Failed) Text(plan.why, color = MaterialTheme.colorScheme.error) else Text(stringResource(R.string.route_none))
                OutlinedButton(onClick = onAgain, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.route_again)) }
            }
        }
    }
}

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
private fun RouteCard(content: @Composable ColumnScope.() -> Unit) = Card(
    Modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = CardShape, elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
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
