package app.ontime.home

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.IconCompat
import app.ontime.MainActivity
import app.ontime.R
import app.ontime.SyncShortcutActivity
import app.ontime.data.store
import app.ontime.rules.Favorite
import app.ontime.rules.Line
import app.ontime.text.Lang
import app.ontime.text.favDetail
import app.ontime.text.favTitle
import app.ontime.text.lineColors

/**
 * Manages the app shortcuts: "Sync now" and one per card, up to the launcher's limit.
 *
 * Rebuilt when the cards change and on every start of the app, which covers language changes.
 */
object Shortcuts {
    const val ACTION_STOP = "app.ontime.OPEN_STOP"
    const val EXTRA_STOP = "stop"

    fun update(context: Context) {
        runCatching {
            val c = Lang.wrap(context)
            val max = ShortcutManagerCompat.getMaxShortcutCountPerActivity(context).coerceIn(1, 5)
            val sync = ShortcutInfoCompat.Builder(context, "sync")
                .setShortLabel(c.getString(R.string.action_sync_now))
                .setIcon(IconCompat.createWithResource(context, R.drawable.ic_sync))
                .setIntent(Intent(context, SyncShortcutActivity::class.java).setAction(Intent.ACTION_VIEW))
                .setRank(0)
                .build()
            val favs = context.store.cards.take(max - 1).mapIndexed { i, f ->
                val nums = f.lines.joinToString(", ") { it.sn }
                ShortcutInfoCompat.Builder(context, "stop:" + f.id)
                    .setShortLabel("$nums · ${short(c, f)}")
                    .setLongLabel(listOf(nums, favTitle(c, f), favDetail(c, f)).filter { it.isNotBlank() }.joinToString(" · "))
                    .setIcon(IconCompat.createWithAdaptiveBitmap(icon(context, f.lines)))
                    .setIntent(
                        Intent(context, MainActivity::class.java).setAction(ACTION_STOP).putExtra(EXTRA_STOP, f.id)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
                    )
                    .setRank(i + 1)
                    .build()
            }
            ShortcutManagerCompat.setDynamicShortcuts(context, listOf(sync) + favs)
        }
    }

    /** Short label: the stop name, or the direction for several stops. */
    private fun short(c: Context, f: Favorite) = f.stops.singleOrNull()?.name ?: favTitle(c, f)

    /** Draws an adaptive icon with the first line's number, followed by "+" if the card has several lines. */
    private fun icon(c: Context, lines: List<Line>): Bitmap {
        val sn = lines.first().sn + if (lines.size > 1) "+" else ""
        val (bg, fg) = lineColors(lines.first().id)
        val px = (108 * c.resources.displayMetrics.density).toInt().coerceAtLeast(108)
        val b = createBitmap(px, px)
        val cv = Canvas(b)
        cv.drawColor(bg.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fg.toInt()
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
            textSize = px * 0.30f
        }
        // Long numbers are scaled down to fit the safe zone
        val safe = px * 0.58f
        val w = p.measureText(sn)
        if (w > safe) p.textSize *= safe / w
        cv.drawText(sn, px / 2f, px / 2f - (p.descent() + p.ascent()) / 2f, p)
        return b
    }
}
