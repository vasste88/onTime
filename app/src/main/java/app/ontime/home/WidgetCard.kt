package app.ontime.home

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.ontime.R
import app.ontime.RefreshAction
import app.ontime.TapSyncActivity
import app.ontime.WidgetConfigActivity
import app.ontime.data.Where
import app.ontime.data.store
import app.ontime.rules.Catch
import app.ontime.rules.Empty
import app.ontime.text.emptyText
import app.ontime.text.favTitle
import app.ontime.text.fromText
import app.ontime.text.positionText
import app.ontime.text.whereText

/** The line widget. Reads the stored data on every composition, which [redrawWidgets] triggers. */
@Composable
internal fun WidgetCard(c: Context, widgetId: Int) {
    val fav = c.store.cardOf(widgetId) ?: return EmptyWidget(c, widgetId)
    val size = LocalSize.current
    val s = WidgetState(c, widgetId, fav, size.height.value, System.currentTimeMillis() / 1000)
    // A tap syncs; with location enabled through an activity, which is required to obtain the position
    val tap = if (Where.on(c)) actionStartActivity<TapSyncActivity>() else actionRunCallback<RefreshAction>()
    val later = s.later(if (size.width < 230.dp) 1 else 2)
    if (size.height < 150.dp) LowWidget(s, later, twoLines = size.height >= 52.dp, tap) else FullWidget(s, later, tap)
}

/** Shown before a card exists; a tap opens the selection. */
@Composable
private fun EmptyWidget(c: Context, widgetId: Int) {
    val configure = Intent(c, WidgetConfigActivity::class.java)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    Column(Frame.padding(12.dp).clickable(actionStartActivity(configure))) {
        Text(c.getString(R.string.app_name), style = TextStyle(color = WInk, fontSize = 18.sp, fontWeight = FontWeight.Bold))
        Text(c.getString(R.string.w_pick), style = TextStyle(color = Mute, fontSize = 13.sp))
    }
}

private val Frame = GlanceModifier.fillMaxSize().background(Inner).cornerRadius(20.dp)

/** One-row layout: the next departure, then the stop and later departures if there is room for [twoLines]. */
@Composable
private fun LowWidget(s: WidgetState, later: String?, twoLines: Boolean, tap: Action) {
    val d = s.next
    Column(Frame.padding(horizontal = 12.dp, vertical = 4.dp).clickable(tap), verticalAlignment = Alignment.CenterVertically) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Badge(s, d?.dep?.line ?: s.fav.lines.first().id, 0.8f) // Reduced so that two lines fit
            Spacer(GlanceModifier.width(10.dp))
            if (d == null) OneLine(emptyText(s.c, s.view.empty ?: Empty.LOADING), Mute, 12.sp, modifier = GlanceModifier.defaultWeight())
            else {
                OneLine("→ ${d.dep.head}", WInk, 14.sp, FontWeight.Bold, GlanceModifier.defaultWeight())
                Countdown(s, d)
                Bell(s, d)
            }
        }
        val below = GlanceModifier.fillMaxWidth().padding(top = 1.dp)
        // A warning about outdated times replaces the second line
        if (twoLines && s.stale != null) OneLine(s.stale, Late, 12.sp, modifier = below)
        else if (twoLines) Row(below, verticalAlignment = Alignment.CenterVertically) {
            if (s.alertText != null) AlertMark() // The text is shown in the app
            OneLine(lowSubtitle(s), Mute, 12.sp, modifier = GlanceModifier.defaultWeight())
            if (later != null) OneLine(" $later", Mute, 12.sp)
        }
    }
}

/** The stop of the departure above, as the one-row layout has no title. */
private fun lowSubtitle(s: WidgetState): String {
    val from = s.next?.from
    return when {
        s.view.several && from != null -> listOfNotNull(positionText(s.c, s.view), fromText(s.c, from))
        s.fav.stops.map { it.name }.distinct().size == 1 -> listOfNotNull(positionText(s.c, s.view), favTitle(s.c, s.fav)) + whereText(s.c, s.view)
        else -> s.subtitle
    }.joinToString(" · ")
}

@Composable
private fun AlertMark() = Text("⚠ ", style = TextStyle(color = Aging, fontSize = 12.sp, fontWeight = FontWeight.Bold))

/** Layout with a title, the alert, and the departures in an inner panel. */
@Composable
private fun FullWidget(s: WidgetState, later: String?, tap: Action) {
    Column(Frame.padding(12.dp).clickable(tap)) {
        Title(s)
        if (s.alertText != null && s.plan.alertLines > 0) {
            Spacer(GlanceModifier.height(4.dp))
            Text(s.alertText, maxLines = s.plan.alertLines, style = TextStyle(color = Aging, fontSize = 12.sp, fontWeight = FontWeight.Bold))
        }
        Spacer(GlanceModifier.height(6.dp))
        // Inner panel with better contrast for the red and green times
        Column(
            GlanceModifier.fillMaxWidth().defaultWeight().background(Panel).cornerRadius(12.dp)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            if (s.view.empty != null) Text(emptyText(s.c, s.view.empty), style = TextStyle(color = Mute, fontSize = 13.sp))
            else s.view.next.take(s.plan.rows).forEachIndexed { i, d ->
                DepartureRow(s, d, withStop = i > 0 || s.strip == null)
                if (i == 0 && s.strip != null) Strip(s, d, s.strip, thenText(s, later), GlanceModifier.defaultWeight())
            }
            if (s.strip == null) {
                // On a separate line to avoid truncation
                thenText(s, later)?.let { Row(GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.End) { OneLine(it, Mute, 12.sp) } }
                Spacer(GlanceModifier.defaultWeight()) // Otherwise the strip fills the remaining space
            }
            if (s.footer != null) OneLine(s.footer, if (s.stale != null) Late else s.dot, 11.sp)
        }
    }
}

/** Later departures as text, unless they have rows of their own. */
private fun thenText(s: WidgetState, later: String?) = later.takeIf { !s.view.mixed || (s.plan.rows == 1 && s.strip != null) }

/** Badges, title and subtitle of the full layout. */
@Composable
private fun Title(s: WidgetState) {
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        s.fav.lines.take(3).forEach {
            Badge(s, it.id, if (s.fav.lines.size == 1) 1f else 0.8f)
            Spacer(GlanceModifier.width(6.dp))
        }
        Column(GlanceModifier.defaultWeight().padding(start = 4.dp)) {
            OneLine(favTitle(s.c, s.fav), WInk, 14.sp, FontWeight.Bold)
            Row(GlanceModifier.fillMaxWidth()) {
                if (s.alertText != null && s.plan.alertLines == 0) AlertMark() // No room for the alert line
                if (s.subtitle.isNotEmpty()) OneLine(s.subtitle.joinToString(" · "), Mute, 12.sp)
            }
        }
    }
}

@Composable
private fun DepartureRow(s: WidgetState, d: Catch, withStop: Boolean) {
    Row(GlanceModifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (s.view.mixed) {
            Badge(s, d.dep.line, 0.65f)
            Spacer(GlanceModifier.width(6.dp))
        }
        Column(GlanceModifier.defaultWeight()) {
            OneLine("→ ${d.dep.head}", WInk, 14.sp, FontWeight.Medium)
            if (withStop && s.view.several && d.from != null) OneLine(fromText(s.c, d.from), Mute, 12.sp)
        }
        Countdown(s, d)
        Bell(s, d)
    }
}
