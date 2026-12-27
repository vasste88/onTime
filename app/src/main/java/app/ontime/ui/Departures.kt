package app.ontime.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
import app.ontime.notify.reminders
import app.ontime.rules.Alert
import app.ontime.rules.CardView
import app.ontime.rules.Leave
import app.ontime.rules.NextLeave
import app.ontime.rules.accessibility
import app.ontime.rules.leaveFor
import app.ontime.rules.remindedBy
import app.ontime.text.countdown
import app.ontime.text.minsTo
import app.ontime.text.text
import app.ontime.text.title

// Alerts and the leave strip of the main screen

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

/** Strip showing the earliest leave time among all cards. A tap scrolls to the card. */
@Composable
fun LeaveStrip(n: NextLeave, now: Long, reminder: Leave?, onRemind: (Leave, Boolean) -> Unit, onOpen: () -> Unit) {
    val ctx = LocalContext.current
    val m = minsTo(n.leaveAt, now)
    val reminded = n.catch.dep.remindedBy(reminder)
    val soft = Color(0xFFE2D3E8)
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp)
            .background(BkkPurple, RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen)
            .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_walk), contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                if (m == 0L) stringResource(R.string.strip_leave_now) else stringResource(R.string.strip_leave_in, m.toInt()),
                color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium,
            )
            Text(
                stringResource(R.string.strip_sub, n.catch.dep.sn, n.catch.dep.head, countdown(ctx, n.catch.dep.t, now)),
                color = soft, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = { onRemind(leaveFor(n.fav, n.catch, ctx.reminders.leadS), !reminded) }) {
            Icon(
                painterResource(if (reminded) R.drawable.ic_bell else R.drawable.ic_bell_outline),
                contentDescription = stringResource(if (reminded) R.string.remind_on else R.string.remind_off),
                tint = Color.White, modifier = Modifier.size(22.dp),
            )
        }
    }
}
