package app.ontime.text

import android.content.Context
import androidx.annotation.DrawableRes
import app.ontime.R
import app.ontime.rules.Kind
import app.ontime.rules.LineId
import app.ontime.rules.LineTable

// Names and colors of lines

/** Name of a line, e.g. "Tram 4" or "4 villamos". */
fun lineLabel(c: Context, line: LineId): String = c.getString(
    R.string.line_label,
    c.getString(
        when (line.kind) {
            Kind.SUBWAY -> R.string.type_subway
            Kind.TRAM -> R.string.type_tram
            Kind.TROLLEYBUS -> R.string.type_trolleybus
            Kind.BUS -> R.string.type_bus
            Kind.OTHER -> R.string.type_line
        },
    ),
    line.sn,
)

/** BKK's color for night buses in the line list. */
private const val NIGHT_HEX = "000000"
private const val NIGHT = 0xFF000000

private const val YELLOW = 0xFFFFD800
private const val RED = 0xFFE41F18
private const val BLUE = 0xFF009EE3
private const val BLACK = 0xFF000000
private const val WHITE = 0xFFFFFFFF

private val METRO_COLORS = mapOf(
    "M1" to (YELLOW to BLACK),
    "M2" to (RED to WHITE),
    "M3" to (0xFF005CA5 to WHITE),
    "M4" to (0xFF4CA22F to WHITE),
)

/** Badge colors (background, text) in ARGB, by type; metro lines have individual colors. */
fun lineColors(line: LineId): Pair<Long, Long> = when (line.kind) {
    Kind.TRAM -> YELLOW to BLACK
    Kind.TROLLEYBUS -> RED to WHITE
    Kind.BUS -> (if (isNight(line)) NIGHT else BLUE) to WHITE
    Kind.SUBWAY -> METRO_COLORS[line.sn] ?: (0xFF5E6167 to WHITE)
    Kind.OTHER -> 0xFF5E6167 to WHITE
}

/** Whether a line is a night bus, by its color or, if unknown, its number. */
fun isNight(line: LineId): Boolean =
    line.kind == Kind.BUS && (LineTable[line]?.let { it.color == NIGHT_HEX } ?: line.sn.matches(Regex("9\\d\\d.*")))

/** Symbol of a vehicle. */
@DrawableRes
fun vehicleIcon(kind: Kind): Int = when (kind) {
    Kind.TRAM -> R.drawable.ic_tram
    Kind.TROLLEYBUS -> R.drawable.ic_trolleybus
    else -> R.drawable.ic_bus
}

/** Outline for the black badges of night buses on dark backgrounds; null for other lines. */
fun lineEdge(line: LineId): Long? = if (isNight(line)) 0xFFA4A4A4 else null

/** Color of a line on its route; night buses use the gray of their outline, which is visible on all backgrounds. */
fun stripColor(line: LineId): Long = lineEdge(line) ?: lineColors(line).first

/** Lines of a kind in BKK's order, optionally limited to night or day buses. */
fun linesOf(kind: Kind, night: Boolean? = null): List<LineId> =
    LineTable.lines.values.filter { it.type == kind && (night == null || (it.color == NIGHT_HEX) == night) }.map { it.id }
