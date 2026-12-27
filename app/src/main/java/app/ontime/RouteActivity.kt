package app.ontime

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.ontime.rules.Place
import app.ontime.text.Lang
import app.ontime.ui.AppTheme
import app.ontime.ui.RouteModel
import app.ontime.ui.RouteScreen

/** Shows the routes from the current position to a place, or the form to add it. */
class RouteActivity : ComponentActivity() {
    companion object {
        private const val EXTRA_PLACE = "place"
        fun intent(c: Context, placeId: String): Intent = Intent(c, RouteActivity::class.java).putExtra(EXTRA_PLACE, placeId)
    }

    private val model: RouteModel by viewModels()
    private var placeId by mutableStateOf(Place.HOME)
    private fun placeIn(i: Intent) = i.getStringExtra(EXTRA_PLACE) ?: Place.HOME

    /** Switches to the place of another button if the screen is still open. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        placeId = placeIn(intent)
    }

    override fun attachBaseContext(base: Context) = super.attachBaseContext(Lang.wrap(base))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        placeId = placeIn(intent)
        setContent { AppTheme { key(placeId) { RouteScreen(placeId, model, onBack = { finish() }) } } }
    }
}
