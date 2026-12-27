package app.ontime

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import app.ontime.data.store
import app.ontime.home.redrawWidgets
import app.ontime.sync.Sched
import app.ontime.text.Lang
import app.ontime.ui.AppTheme
import app.ontime.ui.ConfigScreen

/** Widget configuration: selects the card to show, or always the nearest. */
class WidgetConfigActivity : ComponentActivity() {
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
        val favs = this.store.cards
        setContent {
            AppTheme {
                ConfigScreen(
                    favs,
                    onPick = { target ->
                        this.store.choices.setWidget(id, target)
                        setResult(RESULT_OK, result)
                        lifecycleScope.launch {
                            redrawWidgets(applicationContext)
                            Sched.start(applicationContext)
                            Sched.now(applicationContext)
                            finish()
                        }
                    },
                    onOpenApp = {
                        setResult(RESULT_OK, result)
                        startActivity(Intent(this, MainActivity::class.java))
                        finish()
                    },
                )
            }
        }
    }
}
