package app.ontime

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import app.ontime.data.LineFile
import app.ontime.data.store
import app.ontime.home.redrawWidgets
import app.ontime.notify.CHECK_REMINDER
import app.ontime.notify.reminders
import app.ontime.sync.Sched
import app.ontime.sync.Ticker
import app.ontime.sync.syncer
import app.ontime.home.Shortcuts

// Components started by Android in the background

class RefreshWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result {
        applicationContext.syncer.refresh(force = inputData.getBoolean("force", false))
        Ticker.revive(applicationContext)
        LineFile.update(applicationContext)
        return Result.success()
    }
}

class TickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val c = context.applicationContext
        if (!Ticker.hasWidgets(c)) {
            Ticker.stop(c)
            return
        }
        Ticker.start(c) // Scheduled first, so that a failure below does not break the chain
        c.store.known.tickedAt = System.currentTimeMillis()
        // Due departures are fetched through WorkManager, which also redraws; otherwise only redraw
        if (c.syncer.due()) {
            Sched.tick(c)
        } else {
            val done = goAsync()
            CoroutineScope(Dispatchers.Default).launch {
                try {
                    redrawWidgets(c)
                } finally {
                    done.finish()
                }
            }
        }
    }
}

/**
 * Reschedules the reminder and the widget tick after a reboot, an app update or a change of the "Alarms &
 * reminders" permission. An update also rebuilds the app shortcuts.
 */
class ExactAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        context.reminders.reschedule()
        Ticker.startIfNeeded(context)
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) Shortcuts.update(context)
    }
}

/** Fires the reminder, or for [CHECK_REMINDER] looks up the latest departure time shortly before it. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val c = context.applicationContext
        val done = goAsync()
        // Android limits a receiver to about 10 seconds; after 6 the last known time is used
        val check = scope.launch { c.syncer.checkReminder() }
        scope.launch {
            try {
                withTimeoutOrNull(6_000) { check.join() }
                if (intent.action == CHECK_REMINDER) c.reminders.reschedule() else c.reminders.fire()
                redrawWidgets(c) // Updates the bells
            } finally {
                done.finish()
            }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
