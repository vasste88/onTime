package app.ontime.sync

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import app.ontime.BoardWidgetReceiver
import app.ontime.TickReceiver
import app.ontime.data.store
import app.ontime.notify.canExact

/**
 * Redraws the widgets and fetches due departures every 30 seconds while the phone is awake.
 *
 * Each tick schedules the next one with a non-waking alarm, which is delivered after wake-up if missed. Alarms are
 * exact if permitted; otherwise Android may delay them by up to 3/4 of the interval. setWindow() is not used, as
 * Android 12 and later extend short windows to 10 minutes.
 */
object Ticker {
    const val INTERVAL = 30_000L

    private fun pending(c: Context) = PendingIntent.getBroadcast(
        c, 0, Intent(c, TickReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Schedules the next tick, replacing a pending one. */
    fun start(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java) ?: return
        val at = System.currentTimeMillis() + INTERVAL
        if (canExact(c)) am.setExact(AlarmManager.RTC, at, pending(c))
        else am.set(AlarmManager.RTC, at, pending(c))
    }

    fun stop(c: Context) {
        c.getSystemService(AlarmManager::class.java)?.cancel(pending(c))
    }

    fun hasWidgets(c: Context) = AppWidgetManager.getInstance(c)
        .getAppWidgetIds(ComponentName(c, BoardWidgetReceiver::class.java)).isNotEmpty()

    /** Starts ticking if a widget is placed. */
    fun startIfNeeded(c: Context) {
        if (hasWidgets(c)) start(c)
    }

    /**
     * Restarts the chain of ticks if it was interrupted, e.g. because the process was killed. Called by the
     * periodic sync.
     */
    fun revive(c: Context) {
        if (System.currentTimeMillis() - c.store.known.tickedAt > 120_000L) startIfNeeded(c)
    }
}
