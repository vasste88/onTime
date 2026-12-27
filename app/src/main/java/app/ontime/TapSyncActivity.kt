package app.ontime

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import app.ontime.data.Where
import app.ontime.data.store
import app.ontime.home.redrawWidgets
import app.ontime.sync.Sched

/**
 * Transparent activity opened by a widget tap when location is enabled.
 *
 * Without background access, Android provides the position only while an activity is visible. This one obtains the
 * position (within about 4 seconds), starts a sync and closes; touches pass through to the home screen. Without
 * location a tap runs [RefreshAction] instead.
 */
class TapSyncActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        val c = applicationContext
        c.store.known.busy = true
        lifecycleScope.launch {
            redrawWidgets(c)
            withTimeoutOrNull(4_000) { Where.current(c, waitMs = 3_500) } // Stored for the following sync
            Sched.now(c) // Also clears the "syncing" state and redraws
            finish()
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }
}
