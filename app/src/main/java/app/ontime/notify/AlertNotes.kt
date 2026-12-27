package app.ontime.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.ontime.MainActivity
import app.ontime.R
import app.ontime.data.store
import app.ontime.rules.Alert
import app.ontime.rules.Board
import app.ontime.rules.LineId
import app.ontime.rules.unseenAlerts
import app.ontime.text.Lang
import app.ontime.text.lineLabel
import app.ontime.text.text
import app.ontime.text.title

/**
 * Notifies about new BKK alerts on the user's lines, once per alert (see [unseenAlerts]).
 *
 * Alerts already in force on the first check after installing or enabling are only recorded.
 */
object AlertNotes {
    private const val CHANNEL = "alerts"

    fun setEnabled(c: Context, on: Boolean) {
        c.store.seenAlerts = null // Alerts in force are recorded again without notifying
        c.store.choices.alertNotes = on
    }

    /** Checks the boards of a completed sync for new alerts. */
    fun check(context: Context, boards: Map<String, Board>) {
        val store = context.store
        if (!store.choices.alertNotes) return
        val now = System.currentTimeMillis() / 1000
        // Alerts by id, with the lines they apply to
        val active = linkedMapOf<String, Pair<Alert, MutableSet<LineId>>>()
        boards.values.filter { !it.sample }.flatMap { it.alerts }.filter { it.activeAt(now) }.forEach { a ->
            active.getOrPut(a.id) { a to linkedSetOf() }.second.addAll(a.lines)
        }
        val seen = store.seenAlerts
        val (new, keep) = unseenAlerts(active.keys, seen.orEmpty(), now)
        store.seenAlerts = keep
        if (seen == null || !canNotify(context)) return
        val c = Lang.wrap(context)
        // Hidden alerts count as seen
        val filter = store.choices.alertFilter
        new.mapNotNull { active[it] }.filter { (a, _) -> !filter.hides(a) }.forEach { (a, lines) ->
            val who = lines.joinToString(", ") { lineLabel(c, it) }
            post(c, a, who)
        }
    }

    private fun post(c: Context, a: Alert, who: String) {
        val nm = c.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, c.getString(R.string.alert_channel), NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
        val open = PendingIntent.getActivity(
            c, a.id.hashCode(),
            Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val body = listOf(a.title(c), a.text(c)).filter { it.isNotBlank() }.distinct().joinToString("\n")
        val note = NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_warning)
            .setContentTitle(c.getString(R.string.alert_note_title, who))
            .setContentText(a.title(c))
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setContentIntent(open)
            .setAutoCancel(true)
            .apply { a.end?.let { end -> setTimeoutAfter(maxOf(60_000L, end * 1000 - System.currentTimeMillis())) } }
            .build()
        try {
            NotificationManagerCompat.from(c).notify("alert", a.id.hashCode(), note)
        } catch (e: SecurityException) {
            Log.i("OnTime", "Notifications not allowed")
        }
    }
}
