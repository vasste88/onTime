package app.ontime

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.app.ActivityCompat
import app.ontime.home.Shortcuts
import app.ontime.home.redrawPlaces
import app.ontime.notify.EXTRA_LEAVE
import app.ontime.notify.canNotify
import app.ontime.notify.reminders
import app.ontime.sync.Sched
import app.ontime.sync.Ticker
import app.ontime.text.Lang
import app.ontime.ui.AppTheme
import app.ontime.ui.DialogModel
import app.ontime.ui.MainModel
import app.ontime.ui.MainScreen
import app.ontime.ui.Onboarding
import app.ontime.ui.stored

class MainActivity : ComponentActivity() {
    private val dialogs: DialogModel by viewModels()
    private val model: MainModel by viewModels()
    /** Language this screen was created in. Before Android 13 the activity is recreated manually when it changes. */
    private var lang = ""

    override fun attachBaseContext(base: Context) = super.attachBaseContext(Lang.wrap(base))

    override fun onCreate(savedInstanceState: Bundle?) {
        lang = Lang.current(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Sched.start(this)
        Ticker.startIfNeeded(this)
        setContent {
            AppTheme {
                // The first-run guide is shown until it is completed or skipped
                if (stored { it.choices.onboarded }) MainScreen(model, dialogs)
                else Onboarding(dialogs)
            }
        }
        remindFrom(intent)
        focusFrom(intent)
        Shortcuts.update(this) // Updates the shortcut labels after a language change
        redrawPlaces(this) // Likewise the label of the home button
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        remindFrom(intent)
        focusFrom(intent)
    }

    /** Handles an app shortcut to a card. */
    private fun focusFrom(i: Intent?) {
        if (i?.action == Shortcuts.ACTION_STOP) model.focus = i.getStringExtra(Shortcuts.EXTRA_STOP)
    }

    /** Handles a widget bell that needs a permission: sets the reminder, then requests the permission. */
    private fun remindFrom(i: Intent?) {
        val l = reminders.read(i?.getStringExtra(EXTRA_LEAVE)) ?: return
        i?.removeExtra(EXTRA_LEAVE) // Prevents repetition after a rotation
        model.remind(l)
        if (!canNotify(this) && Build.VERSION.SDK_INT >= 33) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        reminders.reschedule() // Applies a newly granted "Alarms & reminders" permission
        if (Build.VERSION.SDK_INT < 33 && Lang.current(this) != lang) {
            recreate()
        }
    }
}
