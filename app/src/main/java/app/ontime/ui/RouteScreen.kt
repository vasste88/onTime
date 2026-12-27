package app.ontime.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.ontime.R
import app.ontime.data.Where
import app.ontime.data.store
import app.ontime.home.redrawPlaces
import app.ontime.rules.Journey
import app.ontime.rules.Place
import app.ontime.rules.inOrder
import app.ontime.text.hm
import app.ontime.text.minsTo
import app.ontime.text.placeIcon
import app.ontime.text.placeName

/** Routes from the current position to a place, or the form to set it up if it does not exist yet. */
@Composable
fun RouteScreen(placeId: String, model: RouteModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val place = stored { it.choices.place(placeId) }
    var editing by rememberSaveable { mutableStateOf(false) }
    val locationOn = stored { it.choices.useLocation } && onReturn { Where.hasPermission(it) }
    val key = stored { it.choices.key }
    val now = rememberNow()

    LifecycleResumeEffect(place, locationOn, key) {
        if (place != null && locationOn && key.isNotBlank()) model.show(place, key)
        onPauseOrDispose { }
    }

    BackHandler(enabled = place != null && editing) { editing = false }

    Scaffold { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (place == null && placeId != Place.HOME) stringResource(R.string.place_new) else placeName(ctx, place),
                        style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    // The form has its own buttons
                    if (place != null && !editing) TextButton(onClick = onBack) { Text(stringResource(R.string.action_done)) }
                }
                if (place != null && !editing) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(place.address, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    TextButton(onClick = { editing = true }) { Text(stringResource(R.string.place_change)) }
                }
            }
            if (place == null || editing) {
                item {
                    PlaceForm(
                        placeId, place, onCancel = { if (place != null) editing = false else onBack() },
                        onRemove = if (place != null && placeId != Place.HOME) ({
                            onBack()
                            ctx.store.choices.removePlace(placeId)
                            redrawPlaces(ctx)
                        }) else null,
                    ) { editing = false }
                }
                return@LazyColumn
            }
            if (key.isBlank()) {
                item { Text(stringResource(R.string.main_no_key), color = MaterialTheme.colorScheme.error) }
                return@LazyColumn
            }
            if (!locationOn) {
                item {
                    Text(stringResource(R.string.route_needs_location))
                    LocationSteps(on = stored { it.choices.useLocation }, onTurnOn = { Where.use(ctx, true) }, prominent = true)
                }
                return@LazyColumn
            }
            when (val p = model.plan) {
                Plan.Loading -> item {
                    Text(stringResource(R.string.route_loading), modifier = Modifier.padding(bottom = 8.dp))
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                is Plan.Failed -> item { Text(p.why, color = MaterialTheme.colorScheme.error) }
                is Plan.Ready -> {
                    val ways = p.ways.inOrder(now)
                    if (ways.isEmpty()) item { Text(stringResource(R.string.route_none)) }
                    itemsIndexed(ways) { i, j -> JourneyCard(j, place, now, openAtFirst = i == 0) }
                }
            }
            if (model.plan != Plan.Loading) item {
                OutlinedButton(onClick = { model.planAgain(place, key) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.route_again)) }
            }
        }
    }
}

/** One route: when to leave and arrive and the lines in order; a tap shows or hides the details. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JourneyCard(j: Journey, place: Place, now: Long, openAtFirst: Boolean) {
    val ctx = LocalContext.current
    val m = minsTo(j.leave, now).toInt()
    val gray = MaterialTheme.colorScheme.onSurfaceVariant
    var open by rememberSaveable(j.leave, j.arrive) { mutableStateOf(openAtFirst) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().clickable { open = !open }.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (m == 0) stringResource(R.string.strip_leave_now) else stringResource(R.string.strip_leave_in, m),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text("${hm(j.leave)} → ${hm(j.arrive)}", fontWeight = FontWeight.Bold)
                    Text(
                        stringResource(R.string.min_short, mins(j.arrive - j.leave)) + if (open) " ▴" else " ▾",
                        color = gray, style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                j.steps.forEachIndexed { i, s ->
                    if (i > 0) Text("›", color = gray, modifier = Modifier.align(Alignment.CenterVertically))
                    if (s.line == null) Row(Modifier.align(Alignment.CenterVertically), verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_walk), contentDescription = stringResource(R.string.route_walk), tint = gray, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.min_short, mins(s.seconds)), color = gray, style = MaterialTheme.typography.bodyMedium)
                    } else LineChip(s.line)
                }
            }
        }
        if (open) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HorizontalDivider()
            Timeline(j, placeName(ctx, place), placeIcon(place), now)
        }
    }
}
