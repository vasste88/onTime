package app.ontime.text

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import app.ontime.R
import app.ontime.rules.Place

// Names and icons of places

/** An icon with its description for screen readers. */
class PlaceIcon(@DrawableRes val image: Int, @StringRes val label: Int)

/** Icons offered for places, by the name under which they are stored. */
val PLACE_ICONS: Map<String, PlaceIcon> = linkedMapOf(
    "work" to PlaceIcon(R.drawable.ic_place_work, R.string.icon_work),
    "school" to PlaceIcon(R.drawable.ic_place_school, R.string.icon_school),
    "heart" to PlaceIcon(R.drawable.ic_place_heart, R.string.icon_heart),
    "person" to PlaceIcon(R.drawable.ic_place_person, R.string.icon_person),
    "shop" to PlaceIcon(R.drawable.ic_place_shop, R.string.icon_shop),
    "sport" to PlaceIcon(R.drawable.ic_place_sport, R.string.icon_sport),
    "food" to PlaceIcon(R.drawable.ic_place_food, R.string.icon_food),
    "health" to PlaceIcon(R.drawable.ic_place_health, R.string.icon_health),
    "star" to PlaceIcon(R.drawable.ic_place_star, R.string.icon_star),
    "dog" to PlaceIcon(R.drawable.ic_place_dog, R.string.icon_dog),
    "pin" to PlaceIcon(R.drawable.ic_place_pin, R.string.icon_pin),
)
const val DEFAULT_PLACE_ICON = "pin"

/** Name of a place; null stands for a home without an address yet. */
fun placeName(c: Context, p: Place?): String = p?.name?.ifEmpty { null } ?: c.getString(R.string.place_home)

@DrawableRes
fun placeIcon(p: Place?): Int = when {
    p == null || p.id == Place.HOME -> R.drawable.ic_home
    else -> PLACE_ICONS[p.icon]?.image ?: R.drawable.ic_place_pin
}
