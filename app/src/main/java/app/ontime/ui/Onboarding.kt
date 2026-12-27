package app.ontime.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ontime.R
import app.ontime.data.Where
import app.ontime.data.store
import app.ontime.rules.Favorite
import app.ontime.text.favDetail
import app.ontime.text.favTitle

/**
 * First-run guide in five steps: introduction, stops, walk times, location and widget.
 *
 * Shown until completed or skipped; can be reopened from the settings.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Onboarding(dialogs: DialogModel) {
    val ctx = LocalContext.current
    val key = stored { it.choices.key }
    val favs = stored { it.cards }
    val useLoc = stored { it.choices.useLocation }
    var step by rememberSaveable { mutableIntStateOf(0) }
    val last = 4

    // Stored explicitly, as the default would end the guide once a card exists
    LaunchedEffect(Unit) { ctx.store.choices.onboarded = false }

    fun finish() { ctx.store.choices.onboarded = true } // The main screen observes this value

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding().padding(20.dp).fillMaxSize()) {
            // Progress and skip button
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator(
                    progress = { (step + 1) / (last + 1f) },
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { finish() }) { Text(stringResource(R.string.ob_skip)) }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 16.dp)) {
                when (step) {
                    0 -> {
                        StepImage(R.drawable.ob_img_welcome)
                        Text(
                            stringResource(R.string.ob_welcome_title), style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(R.string.ob_welcome_text), style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(16.dp))
                        listOf(R.string.ob_point_live, R.string.ob_point_walk, R.string.ob_point_widget, R.string.ob_point_alerts).forEach {
                            Text("• " + stringResource(it), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 4.dp))
                        }
                        Hint(R.string.disclaimer)
                    }
                    1 -> {
                        StepImage(R.drawable.ob_img_lines)
                        StepTitle(R.string.ob_lines_title, R.string.ob_lines_text)
                        favs.forEach { f -> StopRow(f) }
                        Button(onClick = { dialogs.picking = true }, modifier = Modifier.padding(top = 8.dp)) {
                            Text(stringResource(if (favs.isEmpty()) R.string.ob_lines_pick else R.string.ob_lines_change))
                        }
                        if (key.isBlank()) Text(stringResource(R.string.stop_needs_key), color = MaterialTheme.colorScheme.error)
                        Hint(R.string.ob_lines_hint)
                    }
                    2 -> {
                        StepImage(R.drawable.ob_img_stops)
                        StepTitle(R.string.ob_stops_title, R.string.ob_stops_text)
                        if (favs.isEmpty()) Text(stringResource(R.string.ob_stops_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        favs.forEach { f ->
                            StopRow(f) { WalkButtons(f, ctx.store.known.boards[f.id]?.from.orEmpty()) { dialogs.walkFor = it } }
                        }
                        Hint(R.string.ob_stops_hint)
                    }
                    3 -> {
                        // Location is offered here because the setting is easily overlooked
                        StepImage(R.drawable.ob_img_location)
                        StepTitle(R.string.ob_loc_title, R.string.ob_loc_text)
                        listOf(R.string.ob_loc_point_nearest, R.string.ob_loc_point_walk, R.string.ob_loc_point_private).forEach {
                            Text("• " + stringResource(it), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 4.dp))
                        }
                        LocationSteps(on = useLoc, prominent = true, onTurnOn = {
                            Where.use(ctx, true)
                        })
                        Hint(R.string.ob_loc_hint)
                    }
                    else -> {
                        StepImage(R.drawable.ob_img_widget)
                        StepTitle(R.string.ob_widget_title, R.string.ob_widget_text)
                        // Widgets are added manually, as many launchers ignore requestPinAppWidget
                        HowTo(1, R.drawable.ob_how_press, R.string.ob_how_press)
                        HowTo(2, R.drawable.ob_how_menu, R.string.ob_how_menu)
                        HowTo(3, R.drawable.ob_how_drag, R.string.ob_how_drag)
                        HowTo(4, R.drawable.ob_how_line, R.string.ob_how_line)
                        Highlight(R.drawable.ob_how_many, R.string.ob_many_title, R.string.ob_many_text)
                        Highlight(R.drawable.ob_how_change, R.string.ob_change_title, R.string.ob_change_text)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (step > 0) OutlinedButton(onClick = { step-- }) { Text(stringResource(R.string.ob_back)) }
                Spacer(Modifier.weight(1f))
                Button(onClick = { if (step < last) step++ else finish() }) {
                    Text(
                        stringResource(
                            when {
                                step == 0 -> R.string.ob_start
                                step == last -> R.string.ob_finish
                                step == 1 && favs.isEmpty() -> R.string.ob_later
                                step == 2 && favs.none { f -> f.stops.any { it.walkMin != null } } -> R.string.ob_later
                                step == 3 && !useLoc -> R.string.ob_later
                                else -> R.string.ob_next
                            },
                        ),
                    )
                }
            }
        }
    }

    LineDialogs(dialogs, favs)
}

/** A card added so far, with [action] below. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StopRow(f: Favorite, action: @Composable () -> Unit = {}) {
    Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Column(Modifier.padding(12.dp)) {
            Column {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { f.lines.forEach { LineChip(it.id) } }
                Text(favTitle(LocalContext.current, f), fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 4.dp))
                val detail = favDetail(LocalContext.current, f)
                if (detail.isNotBlank()) Text(
                    detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            action()
        }
    }
}

/** Illustration of a step, generated by tools/make_guide_art.py. */
@Composable
private fun StepImage(res: Int) {
    Image(
        painter = painterResource(res), contentDescription = null, contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(16.dp)),
    )
    Spacer(Modifier.height(16.dp))
}

/** A numbered instruction with a picture. */
@Composable
private fun HowTo(n: Int, pic: Int, text: Int) {
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        HowToPicture(pic)
        Spacer(Modifier.width(14.dp))
        Text("$n.", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(text), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}

/** Highlighted information on widgets. */
@Composable
private fun Highlight(pic: Int, title: Int, text: Int) {
    Card(
        Modifier.fillMaxWidth().padding(bottom = 12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            HowToPicture(pic)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun HowToPicture(pic: Int) = Image(
    painter = painterResource(pic), contentDescription = null,
    modifier = Modifier.size(104.dp).clip(RoundedCornerShape(16.dp)),
)

/** Explanatory text below the controls of a step. */
@Composable
private fun Hint(text: Int) {
    Text(
        stringResource(text), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp),
    )
}

@Composable
private fun StepTitle(title: Int, text: Int) {
    Text(stringResource(title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(16.dp))
}
