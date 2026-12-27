package app.ontime.home

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.layout.size
import app.ontime.BoardWidgetReceiver
import app.ontime.data.store
import app.ontime.rules.Favorite
import app.ontime.rules.sizesFor

/**
 * Sizes the widgets are currently laid out for.
 *
 * Glance reads the sizes only when it starts composing a widget and ignores resizing on Android 12 and later. This
 * set is backed by Compose state, so a change triggers a new composition of running widgets.
 */
internal object WidgetSizes : AbstractSet<DpSize>() {
    private var now by mutableStateOf(setOf(DpSize(230.dp, 52.dp)))
    override val size get() = now.size
    override fun iterator() = now.iterator()

    /** Reads the current widget sizes; returns true if they changed. */
    fun measure(c: Context): Boolean {
        val m = AppWidgetManager.getInstance(c)
        val wide = c.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val new = m.getAppWidgetIds(ComponentName(c, BoardWidgetReceiver::class.java)).flatMap { id ->
            val o = m.getAppWidgetOptions(id)
            val h = o.getInt(if (wide) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
            val w = o.getInt(if (wide) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
            if (h <= 0) emptyList() else sizesFor(w, h)
        }.map { (w, h) -> DpSize(w.dp, h.dp) }.toSet()
        if (new.isEmpty() || new == now) return false
        now = new
        return true
    }
}

/** The cards shown by widgets that are large enough for the route strip. */
fun stripCards(c: Context): List<Favorite> {
    val m = AppWidgetManager.getInstance(c)
    return m.getAppWidgetIds(ComponentName(c, BoardWidgetReceiver::class.java))
        .filter { id -> m.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).let { h -> sizesFor(0, h).any { it.second >= 150 } } }
        .mapNotNull { c.store.cardOf(it) }.distinctBy { it.id }
}
