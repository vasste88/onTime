package app.ontime

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.size
import app.ontime.data.store
import app.ontime.home.labelBitmap
import app.ontime.home.redraws
import app.ontime.rules.Place
import app.ontime.text.Lang
import app.ontime.text.placeIcon
import app.ontime.text.placeName

/** Heights offered to the launcher, which selects the largest that fits, with the diameter of the button for each. */
private val DISCS = listOf(40 to 40, 64 to 44, 71 to 50, 76 to 54)
private const val NAME_DP = 74f

/**
 * Home screen button that shows the routes to a place; looks like an app icon, without a background. The place is
 * chosen in [PlaceConfigActivity].
 */
class PlaceWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(DISCS.map { (height, _) -> DpSize(40.dp, height.dp) }.toSet())

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        provideContent {
            val n by redraws.collectAsState() // As in [BoardWidget]
            key(n) { PlaceButton(Lang.wrap(context), context.store.choices.placeOf(widgetId)) }
        }
    }
}

@Composable
private fun PlaceButton(c: Context, placeId: String) {
    val place = c.store.choices.place(placeId)
    val name = placeName(c, place)
    val height = LocalSize.current.height.value
    val disc = DISCS.last { it.first <= height + 0.5f || it == DISCS.first() }.second
    Column(
        GlanceModifier.fillMaxSize()
            .clickable(actionStartActivity(RouteActivity.intent(c, placeId).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))),
        horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(GlanceModifier.size(disc.dp).background(ImageProvider(R.drawable.place_disc)), contentAlignment = Alignment.Center) {
            // The house fills less of its square than the other icons
            val icon = disc * if (placeId == Place.HOME) 0.46f else 0.39f
            Image(ImageProvider(placeIcon(place)), contentDescription = name, modifier = GlanceModifier.size(icon.dp))
        }
        // The lowest height only has room for the button
        if (disc != DISCS.first().second) Image(ImageProvider(labelBitmap(c, name, NAME_DP)), contentDescription = null)
    }
}

class PlaceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PlaceWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach { context.store.choices.removeWidget(it) }
    }
}
