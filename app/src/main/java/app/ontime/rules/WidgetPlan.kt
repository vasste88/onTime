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
 * Layout of a full-size widget: lines for the alert (0 = marker only), rows of departures and stops in the route
 * strip (0 = no strip).
 */
data class WidgetPlan(val alertLines: Int, val rows: Int, val stops: Int)

/** Minimum and preferred height of a stop in dp; stops stretch to fill the space. */
private const val STOP_MIN = 18f
private const val STOP = 24f

/**
 * Distributes the height [h] in dp.
 *
 * The route strip has priority: its stops are compressed, and the alert line is dropped, before the strip is
 * omitted.
 *
 * [font] is the font scale, [alert] the length of the alert text, [footer] whether a warning is shown, [several]
 * whether departures name their stop, and [departures] the number that may have their own row. [stops] is the length
 * of the strip needed to show an approaching vehicle; it takes precedence over further departures if it fits.
 */
fun planWidget(h: Float, font: Float, alert: Int, footer: Boolean, several: Boolean, departures: Int, hasRoute: Boolean, stops: Int = 3): WidgetPlan {
    // 42 dp of padding and gaps, 36 dp for two lines of text
    val card = h - 42 - 36 * font - (if (footer) 15 * font else 0f)
    val first = 34f + 4 // Row of the next departure plus the padding of the strip
    val row = if (several) 4 + 36 * font else 34f
    // Approximate number of characters in a widget of four columns
    val wanted = if (alert == 0) 0 else if (alert > 52 && h >= 245) 2 else 1
    fun less(lines: Int) = card - (if (lines == 0) 0f else 4 + 16 * lines * font)
    val need = first + 3 * STOP_MIN * font
    val lines = if (hasRoute) (wanted downTo 0).firstOrNull { less(it) >= need } else null
    if (lines == null) return WidgetPlan(wanted, (less(wanted) / row).toInt().coerceIn(1, 6).coerceAtMost(maxOf(1, departures)), 0)
    // Further departures get rows as long as the stops keep their preferred height
    val room = less(lines) - first
    val keep = if (stops * STOP <= room) maxOf(3, stops) else 3
    val more = ((room - keep * STOP) / row).toInt().coerceIn(0, 5).coerceAtMost(maxOf(0, departures - 1))
    return WidgetPlan(lines, 1 + more, maxOf(3, ((room - more * row) / STOP).toInt()))
}
