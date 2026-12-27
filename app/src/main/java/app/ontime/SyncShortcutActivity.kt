package app.ontime

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import app.ontime.sync.Sched
import app.ontime.text.Lang

/** Starts a sync from the "Sync now" app shortcut and closes immediately. */
class SyncShortcutActivity : Activity() {
    override fun attachBaseContext(base: Context) = super.attachBaseContext(Lang.wrap(base))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Sched.now(this)
        Toast.makeText(this, getString(R.string.shortcut_syncing), Toast.LENGTH_SHORT).show()
        finish()
    }
}
