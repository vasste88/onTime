package app.ontime.data

import android.content.SharedPreferences
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import app.ontime.BuildConfig
import app.ontime.rules.Alert
import app.ontime.rules.AlertFilter
import app.ontime.rules.Place
import app.ontime.rules.SavedCard
import app.ontime.rules.with
import app.ontime.rules.wording

/**
 * Everything chosen by the user: cards, places, widget assignments and settings.
 *
 * Written only by user actions, never by a sync. Data received from BKK is stored in [Known].
 */
class Choices internal constructor(private val p: SharedPreferences, private val changed: () -> Unit) {
    private fun save(change: SharedPreferences.Editor.() -> Unit) = p.save(changed, change)
    private fun flag(key: String, on: Boolean) = save { putBoolean(key, on) }

    private val savedCards = Saved("cards", ListSerializer(SavedCard.serializer()), emptyList())
    /** The cards as chosen. Read and changed through [Store.cards] and [Store.changeCards]. */
    internal var cards: List<SavedCard>
        get() = savedCards.get(p)
        set(v) = save { savedCards.put(this, v) }

    /** API key in use: the user's own if set, otherwise the one built into the app. */
    val key: String get() = ownKey.ifBlank { BuildConfig.BKK_KEY }
    /** API key entered by the user, which overrides the built-in one; empty if none. */
    var ownKey: String
        get() = p.getString("key", "") ?: ""
        set(v) = save { if (v.isBlank()) remove("key") else putString("key", v.trim()) }

    /** Whether the phone's position may be used. Changed through [Where.use]. */
    var useLocation: Boolean
        get() = p.getBoolean("useLocation", false)
        internal set(v) = flag("useLocation", v)

    /** Whether the first-run guide was completed or skipped; true by default if cards exist. */
    var onboarded: Boolean
        get() = p.getBoolean("onboarded", cards.isNotEmpty())
        set(v) = flag("onboarded", v)

    /** Id of the card shown in the header of the main screen; null for the one to leave for first. */
    var headCard: String?
        get() = p.getString("headCard", null)
        set(v) = save { if (v == null) remove("headCard") else putString("headCard", v) }

    /** Minutes before the leave time at which the reminder fires. */
    var leadMin: Int
        get() = p.getInt("leadMin", 0)
        set(v) = save { putInt("leadMin", v) }

    /** Whether to notify about new alerts. */
    var alertNotes: Boolean
        get() = p.getBoolean("alertNotes", true)
        set(v) = flag("alertNotes", v)

    /** Whether to hide alerts about step-free access. */
    var hideAccessibility: Boolean
        get() = p.getBoolean("hideAccessibility", false)
        set(v) = flag("hideAccessibility", v)

    private val acknowledged = Saved("knownAlerts", MapSerializer(String.serializer(), Int.serializer()), emptyMap())
    val alertFilter get() = AlertFilter(acknowledged.get(p), hideAccessibility)
    /** Hides an alert until its wording changes, or shows it again if [on] is false. The last 200 are kept. */
    @Synchronized fun acknowledge(a: Alert, on: Boolean = true) {
        val others = acknowledged.get(p) - a.id
        save { acknowledged.put(this, if (on) (others.entries.toList().takeLast(199).associate { it.key to it.value }) + (a.id to a.wording) else others) }
    }

    private val savedPlaces = Saved("places", ListSerializer(Place.serializer()), emptyList())
    /** Destinations for route planning. */
    val places: List<Place> get() = savedPlaces.get(p)
    fun place(id: String): Place? = places.firstOrNull { it.id == id }
    @Synchronized fun setPlace(new: Place) = save { savedPlaces.put(this, places.with(new)) }
    @Synchronized fun removePlace(id: String) = save { savedPlaces.put(this, places.filter { it.id != id }) }
    /** Id of the place shown by a place button; [Place.HOME] if none was chosen or it was removed. */
    fun placeOf(widgetId: Int): String = widget(widgetId)?.takeIf { place(it) != null } ?: Place.HOME

    /** Content of a placed widget: a card id or [NEAREST], or a place id for place buttons. */
    fun widget(widgetId: Int): String? = p.getString("w$widgetId", null)
    fun setWidget(widgetId: Int, target: String) = save { putString("w$widgetId", target) }
    fun removeWidget(widgetId: Int) = save { remove("w$widgetId") }

    companion object {
        const val NEAREST = "nearest"
    }
}
