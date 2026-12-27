package app.ontime.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import app.ontime.BuildConfig
import app.ontime.R
import app.ontime.data.Where
import app.ontime.data.store
import app.ontime.home.redrawWidgets
import app.ontime.notify.AlertNotes
import app.ontime.notify.canNotify
import app.ontime.rules.SyncPlan
import app.ontime.sync.Sched

private val clockFmt = java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")
private fun hms(t: Long) = clockFmt.format(java.time.Instant.ofEpochSecond(t).atZone(java.time.ZoneId.systemDefault()))

/** Result of the last sync. */
@Composable
fun SyncStatusRow(hasKey: Boolean) {
    val ctx = LocalContext.current
    val sync = stored { it.known.sync }
    val now = rememberNow()
    val gray = MaterialTheme.colorScheme.onSurfaceVariant
    val (text, color) = when {
        !hasKey -> stringResource(R.string.sync_no_key) to gray
        sync.busy -> stringResource(R.string.sync_busy) to gray
        sync.failed -> stringResource(R.string.sync_failed, hms(sync.failedAt), sync.error ?: "") +
            (if (sync.okAt > 0) stringResource(R.string.sync_last_good, hms(sync.okAt)) else "") to TroliRed
        sync.okAt == 0L -> stringResource(R.string.sync_never) to gray
        // Same colors as the dot in the widget
        now - sync.okAt > SyncPlan.FAR_S + 95 -> stringResource(R.string.sync_stale, hms(sync.okAt)) to TroliRed
        now - sync.okAt > SyncPlan.FAR_S + 35 -> stringResource(R.string.sync_late, hms(sync.okAt)) to warnYellow()
        else -> stringResource(R.string.sync_ok, hms(sync.okAt)) to okGreen()
    }
    // Only the dot is colored, for readability
    Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("● ", color = color)
        Text(text, fontWeight = FontWeight.Medium)
    }
}

/** Location setting with the required permissions ([LocationSteps]). */
@Composable
fun LocationCard() {
    val ctx = LocalContext.current
    val on = stored { it.choices.useLocation }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.loc_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        stringResource(R.string.loc_desc),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(checked = on, onCheckedChange = {
                    Where.use(ctx, it)
                    Sched.now(ctx)
                })
            }
            if (on) LocationSteps(on = true, onTurnOn = {})
        }
    }
}

/**
 * Location permission status and requests.
 *
 * Foreground access is sufficient (see [Where]). The "full" version additionally offers background access. If the
 * setting is off ([on]), the button enables it through [onTurnOn]. [prominent] selects a filled button.
 */
@Composable
fun LocationSteps(on: Boolean, onTurnOn: () -> Unit, prominent: Boolean = false) {
    val ctx = LocalContext.current
    val fg = onReturn { Where.hasPermission(it) }
    val bg = onReturn { Where.hasBackground(it) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        Sched.now(ctx)
    }

    val askAlways = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        Sched.now(ctx)
    }

    if (on) Text(
        stringResource(if (!fg) R.string.loc_step1 else if (bg) R.string.loc_ok_always else R.string.loc_ok),
        color = if (fg) okGreen() else MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp),
    )
    if (!on || !fg) {
        val go = {
            onTurnOn()
            if (!Where.hasPermission(ctx)) ask.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            ) else Sched.now(ctx)
        }
        if (prominent) Button(onClick = go, modifier = Modifier.padding(top = 8.dp)) { Text(stringResource(R.string.loc_allow)) }
        else TextButton(onClick = go) { Text(stringResource(R.string.loc_allow)) }
    } else if (BuildConfig.BACKGROUND_LOCATION && !bg && Build.VERSION.SDK_INT >= 29) {
        // Background access can only be requested after foreground access; from Android 11 on this opens the
        // system settings
        Text(stringResource(R.string.loc_always_why), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
        val always = { askAlways.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION) }
        if (prominent) Button(onClick = always, modifier = Modifier.padding(top = 8.dp)) { Text(stringResource(R.string.loc_allow_always)) }
        else TextButton(onClick = always) { Text(stringResource(R.string.loc_allow_always)) }
    }
}

/** Settings for alert notifications and accessibility alerts. */
@Composable
fun AlertNotesCard() {
    val ctx = LocalContext.current
    val on = stored { it.choices.alertNotes }
    val allowed = onReturn { canNotify(it) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.alert_notes_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.alert_notes_desc), style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = on, onCheckedChange = {
                    AlertNotes.setEnabled(ctx, it)
                    if (it && !allowed && Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                })
            }
            if (on && !allowed) Text(
                stringResource(R.string.alert_notes_blocked), color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp),
            )
            // Applies to cards, widgets and notifications
            val hide = stored { it.choices.alertFilter.hideAccessibility }
            val scope = rememberCoroutineScope()
            Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.access_title), fontWeight = FontWeight.Medium)
                    Text(stringResource(R.string.access_desc), style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = !hide, onCheckedChange = {
                    ctx.store.choices.hideAccessibility = !it
                    scope.launch { redrawWidgets(ctx) }
                })
            }
        }
    }
}
