// Glance offers colors from resources, which follow the launcher's dark mode, but not as public API
@file:SuppressLint("RestrictedApi")

package app.ontime.home

import android.annotation.SuppressLint
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.ontime.MainActivity
import app.ontime.R
import app.ontime.RemindAction
import app.ontime.notify.EXTRA_LEAVE
import app.ontime.notify.needsApp
import app.ontime.notify.reminders
import app.ontime.rules.Around
import app.ontime.rules.Catch
import app.ontime.rules.LineId
import app.ontime.rules.leaveFor
import app.ontime.rules.toText
import app.ontime.text.approachText
import app.ontime.text.countdown
import app.ontime.text.lineLabel
import app.ontime.text.stripColor
import app.ontime.text.walkText

// Parts of the line widget

// Colors with light and dark variants (values, values-night). The large widget has a frame with an inner panel for
// the departures; the one-row widget consists of the frame only.
internal val Panel = ColorProvider(R.color.w_panel)
internal val Inner = ColorProvider(R.color.w_inner)
internal val WInk = ColorProvider(R.color.w_ink)
internal val Mute = ColorProvider(R.color.w_mute)
internal val Live = ColorProvider(R.color.w_live)
internal val Late = ColorProvider(R.color.w_late)
// A darker yellow is used on light backgrounds for contrast
internal val Aging = ColorProvider(R.color.w_aging)

/** A single line of text. */
@Composable
internal fun OneLine(text: String, color: ColorProvider, size: TextUnit, weight: FontWeight = FontWeight.Normal, modifier: GlanceModifier = GlanceModifier) =
    Text(text, maxLines = 1, modifier = modifier, style = TextStyle(color = color, fontSize = size, fontWeight = weight))

/** Status dot, countdown and leave time, e.g. "● 12 perc (🚶 4 perc)". Green is live, red is delayed. */
@Composable
internal fun Countdown(s: WidgetState, d: Catch) {
    val c = s.c
    val color = when {
        s.stale != null || !d.dep.live -> WInk
        d.dep.delay > 60 -> Late
        else -> Live
    }
    Text("● ", style = TextStyle(color = s.dot, fontSize = 12.sp))
    Text(countdown(c, d.dep.t, s.now), style = TextStyle(color = color, fontSize = 20.sp, fontWeight = FontWeight.Bold))
    val leaveAt = d.leaveAt ?: return
    val small = TextStyle(color = WInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    Text(" (", style = small)
    Image(
        provider = ImageProvider(R.drawable.ic_walk), contentDescription = c.getString(R.string.w_leave),
        colorFilter = ColorFilter.tint(WInk), modifier = GlanceModifier.size(14.dp),
    )
    Text("${countdown(c, leaveAt, s.now)})", style = small)
}

/** Reminder bell, filled if set. Opens the app if a permission has to be requested first. */
@Composable
internal fun Bell(s: WidgetState, d: Catch) {
    val c = s.c
    val on = s.view.reminded(d)
    val leave = leaveFor(s.fav, d, c.reminders.leadS).toText()
    val tap = if (!needsApp(c)) actionRunCallback<RemindAction>(actionParametersOf(RemindAction.LEAVE to leave))
    else actionStartActivity(
        Intent(c, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            // A distinct URI per departure keeps the PendingIntents separate
            .setData("ontime://remind/${s.fav.id}/${d.dep.trip}/${d.dep.t}".toUri())
            .putExtra(EXTRA_LEAVE, leave),
    )
    Box(GlanceModifier.size(30.dp).clickable(tap), contentAlignment = Alignment.Center) {
        Image(
            provider = ImageProvider(if (on) R.drawable.ic_bell else R.drawable.ic_bell_outline),
            contentDescription = c.getString(if (on) R.string.remind_on else R.string.remind_off),
            colorFilter = ColorFilter.tint(if (on) WInk else Mute),
            modifier = GlanceModifier.size(18.dp),
        )
    }
}

/** Line badge at [scale] times its full height of 32 dp. */
@Composable
internal fun Badge(s: WidgetState, line: LineId, scale: Float) {
    val badge = badgeBitmap(s.c, line)
    val px = s.c.resources.displayMetrics.density
    Image(
        provider = ImageProvider(badge), contentDescription = lineLabel(s.c, line),
        modifier = GlanceModifier.size((badge.width / px * scale).dp, (badge.height / px * scale).dp),
    )
}

/** Route strip around the boarding stop, with the later departures ([then]) and the approaching vehicle beside it. */
@Composable
internal fun Strip(s: WidgetState, d: Catch, a: Around, then: String?, modifier: GlanceModifier) {
    // With several stops the walk is shown here, otherwise in the header
    val walk = if (s.view.several) walkText(s.c, d.from) else null
    val n = a.names.size
    Row(modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Column(GlanceModifier.defaultWeight().fillMaxHeight()) {
            a.names.indices.chunked(if (n > 10) n / 2 else n).forEach { part ->
                Column(GlanceModifier.fillMaxWidth().defaultWeight()) {
                    part.forEach { i ->
                        val here = i == a.here
                        Row(GlanceModifier.defaultWeight().fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Rail(s, d.dep.line, a, i)
                            OneLine(
                                listOfNotNull(a.names[i], walk.takeIf { here }).joinToString(" · "), if (here) WInk else Mute, if (here) 14.sp else 12.sp,
                                if (here) FontWeight.Bold else FontWeight.Normal, GlanceModifier.defaultWeight().padding(start = 6.dp),
                            )
                        }
                    }
                }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            if (then != null) OneLine(then, Mute, 12.sp)
            s.approach?.let { OneLine(approachText(s.c, it), WInk, 12.sp, FontWeight.Medium) }
        }
    }
}

/** The line at stop [i] of a route strip, with the stop's dot and the part of the vehicle that is there. */
@Composable
private fun Rail(s: WidgetState, id: LineId, a: Around, i: Int) {
    val color = stripColor(id)
    val line = ImageProvider(colorBitmap(color))
    Box(GlanceModifier.width(20.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
        if (a.above(i) && a.below(i)) Image(line, null, GlanceModifier.width(3.dp).fillMaxHeight(), contentScale = ContentScale.FillBounds)
        else Column(GlanceModifier.fillMaxHeight()) {
            listOf(a.above(i), a.below(i)).forEach { on ->
                val half = GlanceModifier.width(3.dp).defaultWeight()
                if (on) Image(line, null, half, contentScale = ContentScale.FillBounds) else Spacer(half)
            }
        }
        // Midway between two stops, each of the rows shows one half of the vehicle
        when (a.vehicle) {
            i.toDouble() -> VehicleImage(s, id, VehiclePart.WHOLE, Alignment.CenterVertically)
            i + 0.5 -> { Dot(s, color, i == a.here); VehicleImage(s, id, VehiclePart.TOP, Alignment.Bottom) }
            i - 0.5 -> { Dot(s, color, i == a.here); VehicleImage(s, id, VehiclePart.BOTTOM, Alignment.Top) }
            else -> Dot(s, color, i == a.here)
        }
    }
}

@Composable
private fun Dot(s: WidgetState, color: Long, here: Boolean) = Image(ImageProvider(dotBitmap(s.c, color, here)), null, GlanceModifier.size(16.dp))

@Composable
private fun VehicleImage(s: WidgetState, line: LineId, part: VehiclePart, at: Alignment.Vertical) =
    Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment(Alignment.CenterHorizontally, at)) {
        Image(
            ImageProvider(vehicleBitmap(s.c, line, part)), null,
            GlanceModifier.width(20.dp).height(if (part == VehiclePart.WHOLE) 20.dp else 10.dp),
        )
    }
