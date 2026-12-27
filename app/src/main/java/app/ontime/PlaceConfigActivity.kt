package app.ontime

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import app.ontime.data.store
import app.ontime.home.redrawPlaces
import app.ontime.text.Lang
import app.ontime.ui.AppTheme
import app.ontime.ui.PlaceConfigScreen

/** Configuration of a place button: selects the place, or adds one. */
class PlaceConfigActivity : ComponentActivity() {
    override fun attachBaseContext(base: Context) = super.attachBaseContext(Lang.wrap(base))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        setResult(RESULT_CANCELED, result)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        setContent {
            AppTheme {
                PlaceConfigScreen(this.store.choices.placeOf(id)) { placeId ->
                    this.store.choices.setWidget(id, placeId)
                    redrawPlaces(this)
                    setResult(RESULT_OK, result)
                    finish()
                }
            }
        }
    }
}
