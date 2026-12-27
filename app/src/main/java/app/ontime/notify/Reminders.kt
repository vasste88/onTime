package app.ontime.notify

import android.content.Context
import app.ontime.R
import app.ontime.data.PerApp
import app.ontime.data.Store
import app.ontime.data.store
import app.ontime.rules.Leave
import app.ontime.rules.StopDepartures
import app.ontime.rules.Walk
import app.ontime.rules.followed
import app.ontime.rules.leaveOf
import app.ontime.rules.nextCheck

/** The alarms of the reminder, set by Android. */
interface Alarms {
    /** Seconds before the reminder at which the departure is looked up once more. */
    val checks: List<Long>
    /** Whether Android could hold back a further alarm for minutes. */
    val heldBack: Boolean

    /** Sets the alarm for the reminder and the one for the next look-up, if any; both replace the previous ones. */
    fun set(ringAt: Long, checkAt: Long?)
    fun cancel()
}

/** What a reminder can say. */
enum class Ring(val title: Int, val text: Int) {
    SOON(R.string.remind_title_lead, R.string.remind_text),
    NOW(R.string.remind_title, R.string.remind_text),
    CANCELLED(R.string.remind_gone_title, R.string.remind_gone_text),
}

/**
 * Sets, moves and fires the leave reminder (see [Leave]). At most one is set.
 *
 * Calls are serialized: a sync moving the reminder must not bring back one that was just cancelled or has fired.
 */
class Reminders(
    private val store: Store, private val alarms: Alarms, private val show: (Leave, Ring) -> Unit,
    private val now: () -> Long = { System.currentTimeMillis() / 1000 },
) {
    /** The reminder that is set; null once its departure has left. */
    val current: Leave? get() = store.reminder?.takeIf { it.t > now() - 60 }

    /** Lead time in seconds, from the setting. */
    val leadS get() = store.choices.leadMin * 60L

    /** Changes the lead time, also of a reminder already set. */
    @Synchronized fun setLeadMin(m: Int) {
        store.choices.leadMin = m
        current?.let { set(it.copy(leadS = leadS)) }
    }

    @Synchronized fun set(l: Leave) {
        store.reminder = l
        schedule(l)
    }

    @Synchronized fun cancel() {
        store.reminder = null
        alarms.cancel()
    }

    /** Sets the reminder, or cancels it if already set for this departure. */
    @Synchronized fun toggle(l: Leave) {
        if (l.trip.isNotEmpty() && current?.trip == l.trip) cancel() else set(l)
    }

    /** Sets the alarms again, e.g. after a reboot, which clears them. */
    @Synchronized fun reschedule() {
        current?.let(::schedule)
    }

    /** Moves the reminder with new departure times of its stop, or reports that the departure was cancelled. */
    @Synchronized fun follow(at: StopDepartures, walk: Walk?) {
        val l = current ?: return
        val new = followed(l, at, walk)
        if (new == null) {
            cancel()
            show(l, Ring.CANCELLED)
        } else if (new != l) set(new)
    }

    /** Shows the reminder, or sets it again if the departure has been delayed meanwhile. */
    @Synchronized fun fire() {
        val l = current ?: return
        if (l.fireAt > now() + 45 && !alarms.heldBack) return schedule(l)
        cancel()
        show(l, if (l.minutesLeft(now()) > 0) Ring.SOON else Ring.NOW)
    }

    /** Reads a reminder from an intent or a widget; null if its departure has left. */
    fun read(text: String?): Leave? = leaveOf(text)?.takeIf { it.t > now() }?.copy(leadS = leadS) // The setting may have changed

    private fun schedule(l: Leave) =
        alarms.set(maxOf(l.fireAt, now() + 1), if (l.stopId.isEmpty()) null else nextCheck(l.fireAt, now(), alarms.checks))
}

/** The app's reminders. */
val Context.reminders: Reminders by PerApp { c -> Reminders(c.store, PhoneAlarms(c), { l, ring -> showReminder(c, l, ring) }) }
