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

/** What a widget with the card [fav] shows, and how it uses its [height] in dp. [narrow] widgets show fewer words. */
internal class WidgetState(val c: Context, widgetId: Int, val fav: Favorite, val height: Float, val narrow: Boolean, val now: Long) {
    private val known = c.store.known
    val font = maxOf(1f, c.resources.configuration.fontScale)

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

    /** The later departures shown as tags. */
    val later = view.next.drop(1).take(3)
    /** Whether a later departure goes somewhere else or leaves from another stop, so that it needs a row of its own. */
    val laterDiffer = later.any { it.dep.head != next?.dep?.head || it.from?.id != next.from?.id }

    val plan = planWidget(
        height, font, alertText?.length ?: 0,
        footer = stale != null || view.sample, later = if (laterDiffer) later.size else minOf(1, later.size),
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
    /** Color of the status dot; gray while syncing or for sample times. On purple it has colors of its own ([onPanel]). */
    fun dot(onPanel: Boolean) = when (view.fresh.takeIf { !sync.busy } ?: Fresh.UNKNOWN) {
        Fresh.UNKNOWN -> if (onPanel) PanelMute else Mute
        Fresh.GOOD -> if (onPanel) PanelLive else Live
        Fresh.AGING -> if (onPanel) PanelAging else Aging
        Fresh.OLD -> if (onPanel) PanelLate else Late
    }

    /** Footer of large widgets, for problems only. */
    val footer = when {
        sync.busy -> null
        view.sample -> c.getString(R.string.w_sample_key)
        else -> stale
    }

    /** Subtitle, e.g. "Blaha Lujza tér megálló · legközelebbi · 4 perc séta"; an old position first, as low widgets cut off the end. */
    val subtitle = listOfNotNull(positionText(c, view)) + whereText(c, view)

    fun laterText(max: Int) = laterText(c, view, later.take(max), now)
}
