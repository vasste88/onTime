package app.ontime

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Bundle
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.provideContent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import app.ontime.data.store
import app.ontime.home.WidgetCard
import app.ontime.home.WidgetSizes
import app.ontime.home.redrawWidgets
import app.ontime.home.redraws
import app.ontime.notify.reminders
import app.ontime.sync.Sched
import app.ontime.sync.Ticker
import app.ontime.sync.syncer
import app.ontime.text.Lang

/** Home screen widget showing one card, or always the nearest one. */
class BoardWidget : GlanceAppWidget() {
    /**
     * Offers two layouts per widget: one for the height reported by the launcher and one for 22% more.
     *
     * Some launchers report less height than is available, for example when the display size differs from the
     * default. Android selects the taller layout only if it fits; otherwise the route strip stretches over the
     * remaining space (see [planWidget]).
     *
     * Glance does not support sizes per widget, so every widget is laid out for the sizes of all. The number of
     * sizes is kept low because each one is composed on every redraw.
     */
    override val sizeMode = SizeMode.Responsive(WidgetSizes)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        WidgetSizes.measure(context)
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        provideContent {
            // redrawWidgets() increments the counter, and key() forces a full rebuild. Reading the counter alone
            // is not sufficient, as Compose skips calls with unchanged inputs.
            val n by redraws.collectAsState()
            key(n) { WidgetCard(Lang.wrap(context), widgetId) }
        }
    }
}

/** Sets or cancels the leave reminder of a departure. */
class RemindAction : ActionCallback {
    companion object {
        val LEAVE = ActionParameters.Key<String>("leave")
    }

    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val l = context.reminders.read(parameters[LEAVE]) ?: return
        context.reminders.toggle(l)
        redrawWidgets(context)
    }
}

/** Synchronizes after a widget tap without location. */
class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        context.store.known.busy = true
        redrawWidgets(context)
        Sched.now(context) // Replaces a running sync; also clears the "syncing" state and redraws
    }
}

class BoardWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BoardWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        Sched.start(context)
        Ticker.start(context)
    }

    // Also called after a reboot or an app update, both of which clear alarms. Syncs only if data is due: Android
    // may call onUpdate again when a sync job finishes, and an unconditional sync could loop.
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        Ticker.start(context)
        if (context.syncer.due()) Sched.tick(context)
    }

    /** Redraws after a widget is placed or resized, which Glance does not do by itself (see [WidgetSizes]). */
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        if (WidgetSizes.measure(context)) CoroutineScope(Dispatchers.Default).launch { redrawWidgets(context.applicationContext) }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        Sched.stop(context)
        Ticker.stop(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach { context.store.choices.removeWidget(it) }
    }
}
