package app.ontime.notify

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.ontime.MainActivity
import app.ontime.R
import app.ontime.ReminderReceiver
import app.ontime.rules.Leave
import app.ontime.text.Lang
import app.ontime.text.hm
import app.ontime.text.lineLabel

// Android's part of the leave reminder

/** Action of the alarm that looks up the departure before the reminder fires. */
const val CHECK_REMINDER = "app.ontime.CHECK_REMINDER"
/** Extra with a reminder to set, see [toText]. */
const val EXTRA_LEAVE = "leave"
private const val CHANNEL = "leave"
private const val NOTE_ID = 7

internal class PhoneAlarms(private val c: Context) : Alarms {
    private val manager get() = c.getSystemService(AlarmManager::class.java)
    private val old = Build.VERSION.SDK_INT < Build.VERSION_CODES.S

    // Before Android 12 only one such alarm per 9 minutes is delivered in Doze, so a later look-up could delay the
    // reminder, and one set again could be late
    override val checks = if (old) listOf(600L) else listOf(600L, 240L)
    override val heldBack get() = old && c.getSystemService(PowerManager::class.java).isDeviceIdleMode

    /** PendingIntent for the reminder, or for the look-up if [action] is [CHECK_REMINDER]. */
    private fun pending(action: String? = null) = PendingIntent.getBroadcast(
        c, 1, Intent(c, ReminderReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    override fun set(ringAt: Long, checkAt: Long?) {
        at(ringAt, pending())
        if (checkAt != null) at(checkAt, pending(CHECK_REMINDER)) else manager.cancel(pending(CHECK_REMINDER))
    }

    private fun at(t: Long, p: PendingIntent) =
        if (canExact(c)) manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t * 1000, p)
        else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t * 1000, p)

    override fun cancel() {
        manager.cancel(pending())
        manager.cancel(pending(CHECK_REMINDER))
    }
}

/** Shows a reminder notification. */
internal fun showReminder(context: Context, l: Leave, ring: Ring) {
    if (!canNotify(context)) return
    val c = Lang.wrap(context)
    val nm = c.getSystemService(NotificationManager::class.java)
    if (nm.getNotificationChannel(CHANNEL) == null) {
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, c.getString(R.string.remind_channel), NotificationManager.IMPORTANCE_HIGH),
        )
    }
    val open = PendingIntent.getActivity(
        c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val text = c.getString(ring.text, lineLabel(c, l.line), l.head, hm(l.t), l.stopName)
    val note = NotificationCompat.Builder(c, CHANNEL)
        .setSmallIcon(R.drawable.ic_walk)
        .setContentTitle(c.getString(ring.title, l.minutesLeft(System.currentTimeMillis() / 1000)))
        .setContentText(text)
        .setStyle(NotificationCompat.BigTextStyle().bigText(text))
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setContentIntent(open)
        .setAutoCancel(true)
        .setTimeoutAfter(maxOf(60_000L, (l.t + 60) * 1000 - System.currentTimeMillis()))
        .build()
    try {
        NotificationManagerCompat.from(c).notify(NOTE_ID, note)
    } catch (e: SecurityException) {
        Log.i("OnTime", "Notifications not allowed")
    }
}
