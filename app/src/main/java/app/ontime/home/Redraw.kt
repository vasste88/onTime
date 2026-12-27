package app.ontime.home

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import app.ontime.BoardWidget
import app.ontime.PlaceWidget

/** Redraw counter. Running widgets observe it, as Glance redraws them only when an observed value changes. */
internal val redraws = MutableStateFlow(0)

/** Redraws all widgets. Replaces updateAll(), which does not refresh running widgets. */
suspend fun redrawWidgets(c: Context) {
    WidgetSizes.measure(c)
    redraws.update { it + 1 }
    val w = BoardWidget()
    val ids = GlanceAppWidgetManager(c).getGlanceIds(BoardWidget::class.java)
    ids.forEach { id ->
        w.update(c, id) // Also starts widgets that are not running
    }
}

/** Redraws the place buttons after a change, independently of the calling screen. */
fun redrawPlaces(c: Context) {
    val app = c.applicationContext
    redraws.update { it + 1 }
    CoroutineScope(Dispatchers.Default).launch { PlaceWidget().updateAll(app) }
}
