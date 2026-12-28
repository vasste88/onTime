package app.ontime.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import kotlinx.coroutines.launch
import app.ontime.R
import app.ontime.data.store
import app.ontime.home.redrawWidgets
import app.ontime.rules.Alert
import app.ontime.rules.CardView
import app.ontime.rules.accessibility
import app.ontime.text.text
import app.ontime.text.title

// Alerts of the cards

/** Alerts of a card, with access to the hidden ones. */
@Composable
fun Alerts(v: CardView) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var showHidden by remember { mutableStateOf(false) }
    val filter = stored { it.choices.alertFilter }
    fun change(what: () -> Unit) {
        what()
        scope.launch { redrawWidgets(ctx) }
    }
    val several = v.fav.lines.size > 1
    v.alerts.forEach { a ->
        AlertBox(a, several) {
            TextButton(onClick = { change { ctx.store.choices.acknowledge(a) } }) { Text(stringResource(R.string.alert_ok)) }
            if (a.accessibility) TextButton(onClick = { change { ctx.store.choices.hideAccessibility = true } }) {
                Text(stringResource(R.string.alert_hide_access))
            }
        }
    }
    if (v.hiddenAlerts.isEmpty()) return
    TextButton(onClick = { showHidden = !showHidden }, modifier = Modifier.padding(start = 4.dp)) {
        Text(
            pluralStringResource(R.plurals.alert_hidden, v.hiddenAlerts.size, v.hiddenAlerts.size) + if (showHidden) " ▴" else " ▾",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (showHidden) v.hiddenAlerts.forEach { a ->
        AlertBox(a, several) {
            // Alerts hidden by the setting are restored there
            if (filter.acknowledged(a)) TextButton(onClick = { change { ctx.store.choices.acknowledge(a, on = false) } }) {
                Text(stringResource(R.string.alert_unhide))
            } else Text(stringResource(R.string.alert_in_settings), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** A single alert; expands on tap. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlertBox(a: Alert, showLines: Boolean, buttons: @Composable () -> Unit) {
    val ctx = LocalContext.current
    var open by remember(a.id) { mutableStateOf(false) }
    val warn = if (isSystemInDarkTheme()) TramYellow else Color(0xFF9A5B00)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .background(warn.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
            .clickable { open = !open }
            .padding(10.dp),
    ) {
        val on = if (showLines && a.lines.isNotEmpty()) a.lines.joinToString(", ", transform = { it.sn }) + ": " else ""
        Text("⚠ " + on + a.title(ctx), color = warn, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
        val text = a.text(ctx)
        if (text.isNotEmpty() && text != a.title(ctx)) Text(
            text, style = MaterialTheme.typography.bodySmall,
            maxLines = if (open) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis,
        )
        if (open) {
            a.end?.let { end ->
                val fmt = java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)
                    .withLocale(ctx.resources.configuration.locales[0])
                Text(
                    stringResource(R.string.alert_until, fmt.format(java.time.Instant.ofEpochSecond(end).atZone(java.time.ZoneId.systemDefault()))),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (a.url.startsWith("https://")) TextButton(onClick = {
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, a.url.toUri())) }
            }) { Text(stringResource(R.string.alert_details)) }
        }
        FlowRow { buttons() }
    }
}
