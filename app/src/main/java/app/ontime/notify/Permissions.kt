package app.ontime.notify

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import app.ontime.data.store

// Permissions for notifications and exact alarms

fun canNotify(c: Context) = Build.VERSION.SDK_INT < 33 ||
    ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

/** Whether exact alarms are permitted: always before Android 12, by user choice afterwards. */
fun canExact(c: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
    c.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true

/** Intent for the system page of the "Alarms & reminders" permission. */
fun exactSettings(c: Context): Intent = Intent(
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
    else Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
    Uri.fromParts("package", c.packageName, null),
).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/** Whether the app has to be opened to request a permission, which a widget cannot do. */
fun needsApp(c: Context) = !canNotify(c) || (!canExact(c) && !c.store.exactAsked)
