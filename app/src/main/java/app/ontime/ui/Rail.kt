package app.ontime.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Drawing of routes, shared by the cards and the route screen

/** Draws a part of a route from top to bottom: solid for rides, dotted for walks. */
internal fun DrawScope.rail(color: Color, walk: Boolean, from: Float, to: Float) {
    if (to <= from) return
    val x = size.width / 2
    if (walk) drawLine(
        color, Offset(x, from), Offset(x, to), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 9.dp.toPx())),
    ) else drawLine(color, Offset(x, from), Offset(x, to), strokeWidth = 5.dp.toPx())
}

/** A stop: a white dot with a ring in the color of the line. */
@Composable
internal fun StopDot(color: Color, size: Dp) = Canvas(Modifier.size(size)) {
    drawCircle(color)
    drawCircle(Color.White, radius = this.size.minDimension * 0.27f)
}
