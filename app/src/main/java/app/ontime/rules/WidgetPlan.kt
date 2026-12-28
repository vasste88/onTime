package app.ontime.rules

// Use of the space in a widget

/**
 * Returns the sizes to lay out a widget for: the reported one, and one 22% higher unless both use the one-row
 * layout.
 */
fun sizesFor(w: Int, h: Int): List<Pair<Int, Int>> {
    val width = if (w >= 230) 230 else 110 // The layout distinguishes only two widths
    val more = (h * 1.22).toInt()
    return if (more < 150) listOf(width to h) else listOf(width to h, width to more)
}

/**
 * Layout of a full-size widget: lines for the alert (0 = marker only), rows of later departures and stops in the route
 * strip (0 = no strip).
 */
data class WidgetPlan(val alertLines: Int, val rows: Int, val stops: Int)

/** Height from which the time to leave is shown in large type below its label. */
const val TALL = 210f
/** Minimum and preferred height of a stop in dp; stops stretch to fill the space. */
private const val STOP_MIN = 18f
private const val STOP = 24f

/** Height of the purple panel in dp. */
private fun panelHeight(h: Float, font: Float) = maxOf(22f, 19 * font) + if (h >= TALL) 22 + 54 * font else 18 + 27 * font

/**
 * Distributes the height [h] in dp.
 *
 * The route strip has priority: its stops are compressed, and the alert line is dropped, before the strip is
 * omitted. The first row of later departures compresses the stops too, further rows do not.
 *
 * [font] is the font scale, [alert] the length of the alert text, [footer] whether a warning is shown, and [later] the
 * number of rows wanted for later departures. [stops] is the length of the strip needed to show an approaching
 * vehicle; it takes precedence over later departures if it fits.
 */
fun planWidget(h: Float, font: Float, alert: Int, footer: Boolean, later: Int, hasRoute: Boolean, stops: Int = 3): WidgetPlan {
    // Below the panel: 18 dp of padding and the line on the stop
    val card = h - panelHeight(h, font) - 18 - 18 * font - (if (footer) 15 * font else 0f)
    val row = 6 + 24 * font
    // Approximate number of characters in a widget of four columns
    val wanted = if (alert == 0) 0 else if (alert > 52 && h >= 245) 2 else 1
    fun less(lines: Int) = card - (if (lines == 0) 0f else 4 + 16 * lines * font)
    val lines = if (hasRoute) (wanted downTo 0).firstOrNull { less(it) >= 3 * STOP_MIN * font } else null
    if (lines == null) {
        val fits = (wanted downTo 0).firstOrNull { less(it) >= 0 } ?: 0
        return WidgetPlan(fits, (less(fits) / row).toInt().coerceIn(0, later), 0)
    }
    val room = less(lines)
    val keep = if (stops * STOP <= room) maxOf(3, stops) else 3
    val more = ((room - keep * STOP) / row).toInt()
    val rows = maxOf(more, if (room - keep * STOP_MIN * font >= row) 1 else 0).coerceIn(0, later)
    return WidgetPlan(lines, rows, maxOf(keep, ((room - rows * row) / STOP).toInt()))
}
