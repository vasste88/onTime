package app.ontime.ui

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import app.ontime.data.store
import app.ontime.rules.Favorite
import app.ontime.sync.CardEdits
import app.ontime.sync.Sched
import app.ontime.sync.syncer

/** State and actions of the main screen. */
class MainModel(private val app: Application) : AndroidViewModel(app) {
    private val store = app.store

    /** Id of the card to scroll to after a tap on the header; cleared once shown. */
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

    /** Whether a sync requested by [refresh] is running; ends after 10 seconds at the latest, e.g. without a connection. */
    var refreshing by mutableStateOf(false)
        private set

    fun refresh() {
        if (refreshing) return
        refreshing = true
        val start = System.currentTimeMillis() / 1000
        store.known.busy = true
        Sched.now(app)
        viewModelScope.launch {
            // Nothing is requested without cards or a key
            val asks = store.cards.isNotEmpty() && store.choices.key.isNotBlank()
            withTimeoutOrNull(if (asks) 10_000 else 500) { store.changes.first { store.known.sync.run { maxOf(okAt, failedAt) } >= start } }
            refreshing = false
        }
    }

    /** Requests due departures while the screen is open, also without widgets. */
    fun syncIfDue() {
        if (app.syncer.due()) Sched.tick(app)
    }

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
