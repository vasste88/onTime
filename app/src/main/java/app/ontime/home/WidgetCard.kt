package app.ontime.home

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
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
import app.ontime.rules.Empty
import app.ontime.rules.TALL
import app.ontime.text.approachText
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
    val s = WidgetState(c, widgetId, fav, size.height.value, narrow = size.width < 230.dp, System.currentTimeMillis() / 1000)
    // A tap syncs; with location enabled through an activity, which is required to obtain the position
    val tap = if (Where.on(c)) actionStartActivity<TapSyncActivity>() else actionRunCallback<RefreshAction>()
    if (size.height < 150.dp) LowWidget(s, tap) else FullWidget(s, tap)
}

private fun frame(@DrawableRes image: Int) = GlanceModifier.fillMaxSize().background(ImageProvider(image)).cornerRadius(24.dp)

/** Shown before a card exists; a tap opens the selection. */
@Composable
private fun EmptyWidget(c: Context, widgetId: Int) {
    val configure = Intent(c, WidgetConfigActivity::class.java)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    Column(
        frame(R.drawable.widget_low).padding(horizontal = 16.dp, vertical = 4.dp).clickable(actionStartActivity(configure)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OneLine(c.getString(R.string.app_name), PanelInk, 17.sp, FontWeight.Bold)
        OneLine(c.getString(R.string.w_pick), PanelSoft, 13.sp)
    }
}

/**
 * One-row layout, purple throughout: when to leave, then the destination and time, then the stop and later departures,
 * as far as there is room.
 */
@Composable
private fun LowWidget(s: WidgetState, tap: Action) {
    val d = s.next
    val lines = when {
        s.height >= 22 + 58 * s.font -> 3
        s.height >= 52 -> 2
        else -> 1
    }
    Row(
        frame(R.drawable.widget_low).padding(horizontal = 14.dp, vertical = 4.dp).clickable(tap), verticalAlignment = Alignment.CenterVertically,
    ) {
        Badge(s, d?.dep?.line ?: s.fav.lines.first().id, 0.85f)
        Column(GlanceModifier.defaultWeight().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (d == null) {
                if (lines > 1) OneLine(favTitle(s.c, s.fav), PanelInk, 15.sp, FontWeight.Bold)
                OneLine(emptyText(s.c, s.view.empty ?: Empty.LOADING), PanelSoft, 12.sp)
            } else {
                val (label, value) = leaveText(s, d)
                OneLine(if (s.narrow) value else "$label $value".trim(), PanelInk, 17.sp, FontWeight.Bold)
                val rest = GlanceModifier.fillMaxWidth()
                // A warning about outdated times replaces the last line
                if (lines == 3 || (lines == 2 && s.stale == null)) Row(rest, verticalAlignment = Alignment.CenterVertically) {
                    if (lines == 2) Status(s, onPanel = true)
                    PanelDeparture(s, d, 13.sp, GlanceModifier.defaultWeight())
                }
                if (lines > 1 && s.stale != null) OneLine(s.stale, PanelLate, 12.sp)
                else if (lines == 3) Row(rest, verticalAlignment = Alignment.CenterVertically) {
                    Status(s, onPanel = true)
                    OneLine(where(s), PanelSoft, 12.sp, modifier = GlanceModifier.defaultWeight())
                    s.laterText(if (s.narrow) 1 else 2)?.let { OneLine(" $it", PanelSoft, 12.sp) }
                }
            }
        }
        if (d != null) Bell(s, d, 34.dp)
    }
}

/** The dot for the age of the times, and the mark of an alert that is not shown as text. */
@Composable
private fun Status(s: WidgetState, onPanel: Boolean) {
    OneLine("● ", s.dot(onPanel), 11.sp)
    if (s.alertText != null && (onPanel || s.plan.alertLines == 0)) OneLine("⚠ ", if (onPanel) PanelAging else Aging, 12.sp, FontWeight.Bold)
}

/** The boarding stop and the walk, after an old position. */
private fun where(s: WidgetState): String {
    val from = s.next?.from
    return when {
        s.view.several && from != null -> listOfNotNull(positionText(s.c, s.view), fromText(s.c, from))
        s.fav.stops.map { it.name }.distinct().size == 1 -> listOfNotNull(positionText(s.c, s.view), favTitle(s.c, s.fav)) + whereText(s.c, s.view)
        else -> s.subtitle
    }.joinToString(" · ")
}

/** Large layout: the purple panel, and below it the stop, the alert, the route strip and the later departures. */
@Composable
private fun FullWidget(s: WidgetState, tap: Action) {
    val d = s.next
    Column(frame(R.drawable.widget_page).clickable(tap)) {
        TopPanel(s)
        Column(GlanceModifier.fillMaxWidth().defaultWeight().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp)) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Status(s, onPanel = false)
                s.approach?.let { OneLine(approachText(s.c, it) + " · ", WInk, 12.sp, FontWeight.Bold) }
                OneLine(where(s), Mute, 12.sp, modifier = GlanceModifier.defaultWeight())
            }
            if (s.alertText != null && s.plan.alertLines > 0) Text(
                s.alertText, maxLines = s.plan.alertLines, modifier = GlanceModifier.padding(top = 4.dp),
                style = TextStyle(color = Aging, fontSize = 12.sp, fontWeight = FontWeight.Bold),
            )
            if (d != null && s.strip != null) Strip(s, d, s.strip, GlanceModifier.defaultWeight())
            Later(s)
            if (s.strip == null) Spacer(GlanceModifier.defaultWeight()) // Otherwise the strip fills the remaining space
            if (s.footer != null) OneLine(s.footer, if (s.stale != null) Late else Mute, 11.sp)
        }
    }
}

/** When to leave in large type with the reminder button, or why there is no departure. */
@Composable
private fun TopPanel(s: WidgetState) {
    val d = s.next
    val tall = s.height >= TALL
    val edge = if (tall) 10.dp else 8.dp
    Row(
        GlanceModifier.fillMaxWidth().background(ImageProvider(R.drawable.widget_top)).padding(start = 16.dp, end = 14.dp, top = edge, bottom = edge),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(GlanceModifier.defaultWeight()) {
            if (d == null) {
                OneLine(favTitle(s.c, s.fav), PanelInk, 17.sp, FontWeight.Bold)
                OneLine(emptyText(s.c, s.view.empty ?: Empty.LOADING), PanelSoft, 13.sp)
                return@Column
            }
            val (label, value) = leaveText(s, d)
            if (tall && label.isNotEmpty()) OneLine(label, PanelSoft, 12.sp)
            OneLine(if (tall || s.narrow) value else "$label $value".trim(), PanelInk, if (tall && !s.narrow) 28.sp else 20.sp, FontWeight.Bold)
            Row(GlanceModifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Badge(s, d.dep.line, 0.65f)
                Spacer(GlanceModifier.width(6.dp))
                PanelDeparture(s, d, 14.sp, GlanceModifier.defaultWeight())
            }
        }
        if (d != null) {
            Spacer(GlanceModifier.width(10.dp))
            Bell(s, d, if (tall) 44.dp else 38.dp)
        }
    }
}

/** The later departures: each in a row of its own with the destination if they differ and there is room, otherwise side by side. */
@Composable
private fun Later(s: WidgetState) {
    if (s.plan.rows == 0) return
    val ownRows = s.laterDiffer && s.plan.rows >= minOf(2, s.later.size)
    val rows = if (ownRows) s.later.take(s.plan.rows).map { listOf(it) } else listOf(s.later.take(if (s.narrow) 1 else 3))
    rows.forEach { row ->
        Row(GlanceModifier.fillMaxWidth().padding(top = 6.dp)) {
            row.forEachIndexed { i, d ->
                if (i > 0) Spacer(GlanceModifier.width(7.dp))
                Tag(s, d, withHead = ownRows)
            }
        }
    }
}
