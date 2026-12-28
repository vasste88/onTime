package app.ontime.ui

import android.Manifest
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import app.ontime.R
import app.ontime.data.store
import app.ontime.home.redrawWidgets
import app.ontime.notify.canExact
import app.ontime.notify.canNotify
import app.ontime.notify.exactSettings
import app.ontime.notify.reminders
import app.ontime.rules.Leave
import app.ontime.text.Lang
import app.ontime.text.hm

// Setting the leave reminder, shared by the main screen and the route screen

/** Sets the reminder, or cancels it if [on] is false, and confirms it. */
fun remind(c: Context, l: Leave, on: Boolean = true) {
    val app = c.applicationContext
    val text = Lang.wrap(app)
    if (on) app.reminders.set(l) else app.reminders.cancel()
    Toast.makeText(
        app, if (on) text.getString(R.string.remind_set, hm(maxOf(l.ringAt, System.currentTimeMillis() / 1000))) else text.getString(R.string.remind_cancelled),
        Toast.LENGTH_SHORT,
    ).show()
    CoroutineScope(Dispatchers.Default).launch { redrawWidgets(app) } // Updates the bells
}

/** The active reminder, if its departure has not left. Explains the exact alarm permission when it is first set. */
@Composable
fun activeReminder(now: Long): Leave? {
    val l = stored { it.reminder }?.takeIf { it.t > now - 60 }
    if (l != null) ExactAlarmDialog()
    return l
}

/** Returns a function that sets or cancels the reminder, and requests the permission for notifications if needed. */
@Composable
fun rememberRemind(): (Leave, Boolean) -> Unit {
    val ctx = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    return { l, on ->
        remind(ctx, l, on)
        if (on && !canNotify(ctx) && Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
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
