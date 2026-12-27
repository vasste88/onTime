package app.ontime.ui

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import app.ontime.R
import app.ontime.data.store
import app.ontime.home.redrawWidgets
import app.ontime.notify.reminders
import app.ontime.rules.Favorite
import app.ontime.rules.Leave
import app.ontime.sync.CardEdits
import app.ontime.sync.Sched
import app.ontime.sync.syncer
import app.ontime.text.Lang
import app.ontime.text.hm

/** State and actions of the main screen. */
class MainModel(private val app: Application) : AndroidViewModel(app) {
    private val store = app.store

    /** Id of the card to scroll to when opened from an app shortcut; cleared once shown. */
    var focus by mutableStateOf<String?>(null)

    /** The cards in their new order while one is dragged, otherwise null. */
    var dragged by mutableStateOf<List<Favorite>?>(null)
        private set

    /** Moves the card [id] to the place of the card [to]. */
    fun drag(id: Any, to: Any) {
        val l = dragged ?: store.cards
        val i = l.indexOfFirst { it.id == id }
        val j = l.indexOfFirst { it.id == to }
        if (i >= 0 && j >= 0) dragged = l.toMutableList().apply { add(j, removeAt(i)) }
    }

    fun drop() {
        dragged?.let { l -> CardEdits.reorder(app, l.map { it.id }) }
    }

    /** Called when the stored cards changed, e.g. by [drop]. */
    fun dropped() {
        dragged = null
    }

    fun syncNow() {
        store.known.busy = true
        Sched.now(app)
        toast(R.string.toast_syncing)
    }

    /** Requests due departures while the screen is open, also without widgets. */
    fun syncIfDue() {
        if (app.syncer.due()) Sched.tick(app)
    }

    /** Sets the reminder, or cancels it if [on] is false. */
    fun remind(l: Leave, on: Boolean = true) {
        if (on) {
            app.reminders.set(l)
            toast(R.string.remind_set, hm(maxOf(l.ringAt, System.currentTimeMillis() / 1000)))
        } else {
            app.reminders.cancel()
            toast(R.string.remind_cancelled)
        }
        viewModelScope.launch { redrawWidgets(app) } // Updates the bells
    }

    private fun toast(text: Int, vararg args: Any) = Toast.makeText(app, Lang.wrap(app).getString(text, *args), Toast.LENGTH_SHORT).show()

    private val network = app.getSystemService(ConnectivityManager::class.java)
    /** Synchronizes as soon as the connection is restored. */
    private val onNetwork = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            if (store.known.sync.failed && store.cards.isNotEmpty()) Sched.now(app)
        }
    }

    init {
        runCatching { network.registerDefaultNetworkCallback(onNetwork) }
    }

    override fun onCleared() {
        runCatching { network.unregisterNetworkCallback(onNetwork) }
    }
}
