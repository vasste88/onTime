package app.ontime.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import androidx.core.graphics.createBitmap
import app.ontime.R
import app.ontime.rules.LineId
import app.ontime.text.lineColors
import app.ontime.text.lineEdge
import app.ontime.text.vehicleIcon

// Bitmaps for the widgets. Glance has no drawing API, and some launchers alter the colors of views in dark mode
// but not those of images.

/** Badges are cached, as widgets are redrawn on the main thread. */
private val badgeCache = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()
internal fun badgeBitmap(c: Context, line: LineId): Bitmap =
    badgeCache.getOrPut("$line:${c.resources.displayMetrics.density}") { drawBadge(c, line) }

private fun drawBadge(c: Context, line: LineId): Bitmap {
    val (bg, fg) = lineColors(line)
    val d = c.resources.displayMetrics.density
    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fg.toInt()
        textSize = 22f * d
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    val h = 32f * d
    val w = maxOf(h, text.measureText(line.sn) + 16f * d)
    val bmp = createBitmap(w.toInt(), h.toInt())
    val canvas = Canvas(bmp)
    canvas.drawRoundRect(RectF(0f, 0f, w, h), 6f * d, 6f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg.toInt() })
    lineEdge(line)?.let { edge ->
        val o = 0.75f * d // Half the line width, keeps the outline within the badge
        canvas.drawRoundRect(RectF(o, o, w - o, h - o), 6f * d - o, 6f * d - o, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2 * o
            color = edge.toInt()
        })
    }
    val fm = text.fontMetrics
    canvas.drawText(line.sn, w / 2, h / 2 - (fm.ascent + fm.descent) / 2, text)
    return bmp
}

/** Draws a stop of the route strip: a ring in [color]. */
internal fun dotBitmap(c: Context, color: Long): Bitmap = badgeCache.getOrPut("dot:$color:${c.resources.displayMetrics.density}") {
    val d = c.resources.displayMetrics.density
    val bmp = createBitmap((16 * d).toInt(), (16 * d).toInt())
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color.toInt() }
    canvas.drawCircle(8 * d, 8 * d, 5.5f * d, paint)
    canvas.drawCircle(8 * d, 8 * d, 3f * d, paint.apply { this.color = android.graphics.Color.WHITE })
    bmp
}

/** Draws the boarding stop: a walking figure on a green circle, 20 dp wide. */
internal fun boardingBitmap(c: Context): Bitmap {
    val green = c.getColor(R.color.w_live)
    return badgeCache.getOrPut("boarding:$green:${c.resources.displayMetrics.density}") {
        val size = (20 * c.resources.displayMetrics.density).toInt()
        val bmp = createBitmap(size, size)
        val canvas = Canvas(bmp)
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = green })
        c.getDrawable(R.drawable.ic_walk)?.mutate()?.apply {
            setTint(c.getColor(R.color.w_page))
            val edge = (size * 0.15f).toInt()
            setBounds(edge, edge, size - edge, size - edge)
            draw(canvas)
        }
        bmp
    }
}

/** A single pixel of [color], stretched to draw lines. */
internal fun colorBitmap(color: Long): Bitmap =
    badgeCache.getOrPut("color:$color") { createBitmap(1, 1).apply { eraseColor(color.toInt()) } }

/**
 * Draws a name in white with a shadow, like the labels of launchers, to be readable on any wallpaper. Names wider than
 * [maxDp] are cut off. Follows the font size of the phone.
 */
internal fun labelBitmap(c: Context, name: String, maxDp: Float): Bitmap {
    val m = c.resources.displayMetrics
    val size = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12f, m)
    return badgeCache.getOrPut("label:$name:$maxDp:$size") {
        val blur = 2.5f * m.density
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = size
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setShadowLayer(blur, 0f, m.density, 0xB0000000.toInt())
        }
        val text = TextUtils.ellipsize(name, paint, maxDp * m.density - 2 * blur, TextUtils.TruncateAt.END).toString()
        val fm = paint.fontMetrics
        val bmp = createBitmap((paint.measureText(text) + 2 * blur).toInt() + 1, (fm.descent - fm.ascent + 2 * blur).toInt() + 1)
        Canvas(bmp).drawText(text, blur, blur - fm.ascent, paint)
        bmp
    }
}

internal enum class VehiclePart { WHOLE, TOP, BOTTOM }

/** Draws a vehicle, or one half of it: its symbol on a circle in the color of the line, 20 dp wide. */
internal fun vehicleBitmap(c: Context, line: LineId, part: VehiclePart): Bitmap =
    badgeCache.getOrPut("vehicle:$line:$part:${c.resources.displayMetrics.density}") {
        val half = (10 * c.resources.displayMetrics.density).toInt()
        val r = half.toFloat()
        val (bg, fg) = lineColors(line)
        val bmp = createBitmap(2 * half, if (part == VehiclePart.WHOLE) 2 * half else half)
        val canvas = Canvas(bmp)
        if (part == VehiclePart.BOTTOM) canvas.translate(0f, -r)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // Gray outline, visible on light and dark backgrounds
        canvas.drawCircle(r, r, r, paint.apply { color = 0xFF5E6167.toInt() })
        canvas.drawCircle(r, r, r * 0.87f, paint.apply { color = bg.toInt() })
        c.getDrawable(vehicleIcon(line.kind))?.mutate()?.apply {
            setTint(fg.toInt())
            val edge = (r * 0.42f).toInt()
            setBounds(edge, edge, 2 * half - edge, 2 * half - edge)
            draw(canvas)
        }
        bmp
    }
