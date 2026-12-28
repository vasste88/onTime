package app.ontime.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import app.ontime.R
import app.ontime.bkk.Futar
import app.ontime.data.Where
import app.ontime.rules.Journey
import app.ontime.rules.Place
import app.ontime.sync.errorText
import app.ontime.text.Lang

/** Routes older than this are planned again when the screen is reopened. */
private const val REPLAN_MS = 60_000L

sealed interface Plan {
    data object Loading : Plan
    data class Failed(val why: String) : Plan
    data class Ready(val ways: List<Journey>) : Plan
}

/** Plans the routes of the route screen. Kept when the screen is rotated. */
class RouteModel(private val app: Application) : AndroidViewModel(app) {
    var plan by mutableStateOf<Plan>(Plan.Loading)
        private set
    /** Whether new routes are being planned while [plan] still shows the old ones. */
    var refreshing by mutableStateOf(false)
        private set
    /** What [plan] was made for: the place and the API key. */
    private var asked: Pair<Place, String>? = null
    private var doneAt = 0L
    private var job: Job? = null

    /** Plans the routes to [to], unless they are being planned or recent. */
    fun show(to: Place, key: String) {
        val old = job?.isActive != true && System.currentTimeMillis() - doneAt > REPLAN_MS
        if (asked != to to key || old) planAgain(to, key)
    }

    fun planAgain(to: Place, key: String) {
        val keep = plan is Plan.Ready && asked?.first == to
        asked = to to key
        job?.cancel()
        if (!keep) plan = Plan.Loading
        refreshing = keep
        job = viewModelScope.launch {
            plan = try {
                val from = Where.recent(app)
                if (from == null) Plan.Failed(Lang.wrap(app).getString(R.string.route_no_position))
                else Plan.Ready(Futar.plan(key, from, to))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Plan.Failed(errorText(app, e))
            }
            doneAt = System.currentTimeMillis()
            refreshing = false
        }
    }
}
