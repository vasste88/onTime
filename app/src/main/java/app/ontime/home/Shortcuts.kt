package app.ontime.home

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.IconCompat
import app.ontime.R
import app.ontime.RouteActivity
import app.ontime.SyncShortcutActivity
import app.ontime.data.store
import app.ontime.rules.Place
import app.ontime.rules.withHome
import app.ontime.text.Lang
import app.ontime.text.placeIcon
import app.ontime.text.placeName

/**
 * Manages the app shortcuts: "Sync now" and one per place, up to the launcher's limit.
 *
 * Rebuilt when the places change, after an update and on every start of the app, which covers language changes.
 */
object Shortcuts {
    private const val PLACE = "place:"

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
            val places = context.store.choices.places.withHome().mapIndexed { i, (id, place) ->
                ShortcutInfoCompat.Builder(context, PLACE + id)
                    .setShortLabel(placeName(c, place))
                    .setIcon(IconCompat.createWithAdaptiveBitmap(icon(context, id, place)))
                    .setIntent(RouteActivity.intent(context, id).setAction(Intent.ACTION_VIEW))
                    .setRank(i + 1)
                    .build()
            }
            ShortcutManagerCompat.setDynamicShortcuts(context, listOf(sync) + places.take(max - 1))
            updatePinned(context, places, c.getString(R.string.shortcut_place_gone))
        }
    }

    /** Updates the shortcuts dragged onto the home screen, and disables those of removed places. */
    private fun updatePinned(context: Context, places: List<ShortcutInfoCompat>, gone: String) {
        val pinned = ShortcutManagerCompat.getShortcuts(context, ShortcutManagerCompat.FLAG_MATCH_PINNED).map { it.id }
        val (kept, removed) = pinned.filter { it.startsWith(PLACE) }.partition { id -> places.any { it.id == id } }
        val current = places.filter { it.id in kept }
        if (current.isNotEmpty()) {
            ShortcutManagerCompat.enableShortcuts(context, current) // The id of a removed place may be in use again
            ShortcutManagerCompat.updateShortcuts(context, current)
        }
        if (removed.isNotEmpty()) ShortcutManagerCompat.disableShortcuts(context, removed, gone)
    }

    /** Draws an adaptive icon that looks like the place button (place_disc.xml), 72 of its 108 units being visible. */
    private fun icon(c: Context, id: String, place: Place?): Bitmap {
        val px = (108 * c.resources.displayMetrics.density).toInt().coerceAtLeast(108)
        val unit = px / 108f
        val b = createBitmap(px, px)
        val cv = Canvas(b)
        cv.drawColor(c.getColor(R.color.ic_bg))
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 5.3f * unit
        }
        cv.drawCircle(px / 2f, px / 2f, 27.3f * unit, ring)
        // The house fills less of its square than the other icons
        val size = ((if (id == Place.HOME) 33 else 28) * unit).toInt()
        c.getDrawable(placeIcon(place))?.mutate()?.apply {
            setTint(Color.WHITE)
            setBounds((px - size) / 2, (px - size) / 2, (px + size) / 2, (px + size) / 2)
            draw(cv)
        }
        return b
    }
}
