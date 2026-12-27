package app.ontime.home

import android.content.Context
import app.ontime.R
import app.ontime.data.Choices
import app.ontime.data.Where
import app.ontime.data.store
import app.ontime.notify.reminders
import app.ontime.rules.Favorite
import app.ontime.rules.Fresh
import app.ontime.rules.approach
import app.ontime.rules.cardView
import app.ontime.rules.halves
import app.ontime.rules.planWidget
import app.ontime.rules.withVehicle
import app.ontime.text.laterText
import app.ontime.text.positionText
import app.ontime.text.staleText
import app.ontime.text.title
import app.ontime.text.whereText

/** What a widget with the card [fav] shows, and how it uses its [height] in dp. */
internal class WidgetState(val c: Context, widgetId: Int, val fav: Favorite, height: Float, val now: Long) {
    private val known = c.store.known

    val view = cardView(
        fav, known.boards[fav.id], now, c.reminders.current, Where.on(c),
        nearestCard = if (c.store.choices.widget(widgetId) == Choices.NEAREST) known.nearest != null else null,
        positionAt = Where.onTapOnly(c),
        filter = c.store.choices.alertFilter,
    )
    val next = view.next.firstOrNull()

    /** Outdated times are labelled and not shown in the live colors. */
    val stale = view.stale?.let { staleText(c, it) }

    /** Title of the first alert with the number of further ones, e.g. "⚠ Pótlóbusz közlekedik · +1 további". */
    val alertText = view.alerts.firstOrNull()?.let {
        "⚠ " + it.title(c) + if (view.alerts.size > 1) " · " + c.getString(R.string.alert_more, view.alerts.size - 1) else ""
    }

    private val vehicle = next?.let { known.vehicles[it.dep.trip] }?.takeIf { stale == null }
    /** How far the approaching vehicle is from the boarding stop. */
    val approach = next?.let { vehicle?.approach(it.dep.stop, now) }

    val plan = planWidget(
        height, maxOf(1f, c.resources.configuration.fontScale), alertText?.length ?: 0,
        footer = stale != null || view.sample, view.several, departures = if (view.mixed) view.next.size else 1,
        hasRoute = strip(3) != null,
        stops = approach?.let { it.away + 1 } ?: 0,
    )

    /** Route strip of the next departure; starts at the approaching vehicle if there is room. */
    val strip = if (plan.stops == 0) null else {
        // Glance limits a column to ten children, so longer strips are split into two equal halves
        val s = strip(if (plan.stops <= 10) plan.stops else minOf(plan.stops, 20) / 2 * 2)
        val n = s?.names?.size ?: 0
        (if (n > 10 && n % 2 == 1) strip(n - 1) else s)?.let { it.copy(vehicle = it.vehicle?.let(::halves)) }
    }

    private fun strip(max: Int) = next?.let { view.path?.withVehicle(it.dep.stop, vehicle, max, now) }

    private val sync = known.sync
    /** Color of the status dot before each departure; gray while syncing or for sample times. */
    val dot = if (sync.busy) Mute else when (view.fresh) {
        Fresh.UNKNOWN -> Mute
        Fresh.GOOD -> Live
        Fresh.AGING -> Aging
        Fresh.OLD -> Late
    }

    /** Footer of large widgets, for problems only. */
    val footer = when {
        sync.busy -> null
        view.sample -> c.getString(R.string.w_sample_key)
        else -> stale
    }

    /** Subtitle, e.g. "Blaha Lujza tér megálló · legközelebbi · 4 perc séta"; an old position first, as low widgets cut off the end. */
    val subtitle = listOfNotNull(positionText(c, view)) + whereText(c, view)

    fun later(max: Int) = laterText(c, view, view.next.drop(1).take(max), now)
}
