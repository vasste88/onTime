// Glance offers colors from resources, which follow the launcher's dark mode, but not as public API
@file:SuppressLint("RestrictedApi")

package app.ontime.home

import android.annotation.SuppressLint
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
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
import androidx.glance.background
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
import app.ontime.text.countdown
import app.ontime.text.hm
import app.ontime.text.lineLabel
import app.ontime.text.minsTo
import app.ontime.text.stripColor

// Parts of the line widget

// Colors with light and dark variants (values, values-night), for the part of the large widget below the panel
internal val WInk = ColorProvider(R.color.w_ink)
internal val Mute = ColorProvider(R.color.w_mute)
internal val Live = ColorProvider(R.color.w_live)
internal val Late = ColorProvider(R.color.w_late)
// A darker yellow is used on light backgrounds for contrast
internal val Aging = ColorProvider(R.color.w_aging)

// Colors on the purple panel, the same in both modes
internal val PanelInk = ColorProvider(Color.White)
internal val PanelSoft = ColorProvider(Color(0xFFE9D3F1))
internal val PanelMute = ColorProvider(Color(0xFFC6C6C6))
internal val PanelLive = ColorProvider(Color(0xFF98C421))
internal val PanelLate = ColorProvider(Color(0xFFFFA399))
internal val PanelAging = ColorProvider(Color(0xFFFFD800))
private val BellInk = ColorProvider(Color(0xFF1E1E1E))

/** A single line of text. */
@Composable
internal fun OneLine(text: String, color: ColorProvider, size: TextUnit, weight: FontWeight = FontWeight.Normal, modifier: GlanceModifier = GlanceModifier) =
    Text(text, maxLines = 1, modifier = modifier, style = TextStyle(color = color, fontSize = size, fontWeight = weight))

/** When to leave for [d], e.g. "Indulj" and "3 perc múlva"; without a walk, when it departs. The label may be empty. */
internal fun leaveText(s: WidgetState, d: Catch): Pair<String, String> {
    val c = s.c
    val at = d.leaveAt ?: d.dep.t
    val m = minsTo(at, s.now).toInt()
    if (m == 0 && d.leaveAt != null) return "" to c.getString(R.string.strip_leave_now)
    val value = when {
        s.narrow || m == 0 -> countdown(c, at, s.now)
        m < 60 -> c.getString(R.string.head_in, m)
        else -> c.getString(R.string.head_at, hm(at))
    }
    return c.getString(if (d.leaveAt != null) R.string.head_leave else R.string.head_departs) to value
}

/** Destination and time of a departure on the panel, e.g. "→ Újbuda-központ M · 17:43". Green is live, red is delayed. */
@Composable
internal fun PanelDeparture(s: WidgetState, d: Catch, size: TextUnit, modifier: GlanceModifier = GlanceModifier) =
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        val color = when {
            s.stale != null || !d.dep.live -> PanelInk
            d.dep.delay > 60 -> PanelLate
            else -> PanelLive
        }
        OneLine("→ ${d.dep.head}", PanelInk, size, modifier = GlanceModifier.defaultWeight())
        OneLine("  ${hm(d.dep.t)}", color, size, FontWeight.Bold)
    }

/** A later departure as a tag, [withHead] if it goes somewhere else or leaves from another stop. */
@Composable
internal fun Tag(s: WidgetState, d: Catch, withHead: Boolean) =
    Row(
        GlanceModifier.height((24 * s.font).dp).background(ImageProvider(R.drawable.widget_tag)).padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (s.fav.lines.size > 1) {
            Badge(s, d.dep.line, 0.5f)
            Spacer(GlanceModifier.width(6.dp))
        }
        OneLine(countdown(s.c, d.dep.t, s.now), WInk, 13.sp, FontWeight.Bold)
        if (withHead) {
            val stop = d.from?.name?.takeIf { it != s.next?.from?.name }
            OneLine(listOfNotNull("  → ${d.dep.head}", stop).joinToString(" · "), Mute, 12.sp)
        }
    }

/** Reminder button on the panel, filled if set. Opens the app if a permission has to be requested first. */
@Composable
internal fun Bell(s: WidgetState, d: Catch, size: Dp) {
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
    Box(
        GlanceModifier.size(size).background(ImageProvider(if (on) R.drawable.widget_bell_on else R.drawable.widget_bell_off)).clickable(tap),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(if (on) R.drawable.ic_bell else R.drawable.ic_bell_outline),
            contentDescription = c.getString(if (on) R.string.remind_on else R.string.remind_off),
            colorFilter = ColorFilter.tint(if (on) BellInk else PanelInk),
            modifier = GlanceModifier.size(size * 0.5f),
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

/** Route strip around the boarding stop, with the approaching vehicle. */
@Composable
internal fun Strip(s: WidgetState, d: Catch, a: Around, modifier: GlanceModifier) {
    val n = a.names.size
    Column(modifier.fillMaxWidth()) {
        a.names.indices.chunked(if (n > 10) n / 2 else n).forEach { part ->
            Column(GlanceModifier.fillMaxWidth().defaultWeight()) {
                part.forEach { i ->
                    val here = i == a.here
                    Row(GlanceModifier.defaultWeight().fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Rail(s, d.dep.line, a, i)
                        OneLine(
                            a.names[i], if (here) WInk else Mute, if (here) 14.sp else 12.sp,
                            if (here) FontWeight.Bold else FontWeight.Normal, GlanceModifier.defaultWeight().padding(start = 6.dp),
                        )
                    }
                }
            }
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
private fun Dot(s: WidgetState, color: Long, here: Boolean) =
    if (here) Image(ImageProvider(boardingBitmap(s.c)), null, GlanceModifier.size(20.dp))
    else Image(ImageProvider(dotBitmap(s.c, color)), null, GlanceModifier.size(16.dp))

@Composable
private fun VehicleImage(s: WidgetState, line: LineId, part: VehiclePart, at: Alignment.Vertical) =
    Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment(Alignment.CenterHorizontally, at)) {
        Image(
            ImageProvider(vehicleBitmap(s.c, line, part)), null,
            GlanceModifier.width(20.dp).height(if (part == VehiclePart.WHOLE) 20.dp else 10.dp),
        )
    }
