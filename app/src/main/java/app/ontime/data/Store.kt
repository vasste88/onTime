package app.ontime.data

import android.content.Context
import android.content.SharedPreferences
import kotlin.reflect.KProperty
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import app.ontime.rules.Facts
import app.ontime.rules.Favorite
import app.ontime.rules.Leave
import app.ontime.rules.Pos
import app.ontime.rules.SavedCard
import app.ontime.rules.joined

/**
 * Everything the app remembers. Its only owner: all other code reads and changes it here. Excepted are the language,
 * which is needed before anything else, and the line list.
 *
 * [file] opens a file by name.
 */
class Store(file: (String) -> SharedPreferences) {
    /** Counts the changes; observed by the screens. */
    val changes: StateFlow<Int> get() = count
    private val count = MutableStateFlow(0)
    private fun changed() = count.update { it + 1 }

    /** What the user chose. */
    val choices = Choices(file("choices"), ::changed)
    /** What BKK said. */
    val known = Known(file("known"), ::changed)

    private val whereFile = file("where")
    private val reminderFile = file("reminder")
    private val alertFile = file("alertnotes")

    /** The cards with BKK's data on their stops and lines. */
    val cards: List<Favorite>
        get() {
            val cards = choices.cards
            val facts = known.facts
            // Cached until either source changes; both return the same instance until then
            last?.let { (cs, fs, v) -> if (cs === cards && fs === facts) return v }
            return joined(cards, facts).also { last = Triple(cards, facts, it) }
        }
    @Volatile private var last: Triple<List<SavedCard>, Facts, List<Favorite>>? = null

    /** Returns the card currently shown by a widget. */
    fun cardOf(widgetId: Int): Favorite? {
        val id = choices.widget(widgetId).let { if (it == Choices.NEAREST) known.nearest else it }
        return cards.firstOrNull { it.id == id } ?: cards.firstOrNull()
    }

    /** Changes the cards. */
    fun changeCards(change: (List<Favorite>) -> List<Favorite>) = synchronized(known) {
        // Under the lock of [Known.learn]: a concurrent sync drops data on stops that are not on any card
        val new = change(cards)
        // New stops carry position and lines from BKK's stop list
        known.learn { k -> k.withStops(new.flatMap { it.stops }) }
        choices.cards = new.map { it.saved() }
    }

    /** The last position of the phone; null if none is stored. Changes are not reported to the screens. */
    var position: Pos?
        get() {
            val lat = whereFile.getString("lat", null)?.toDoubleOrNull() ?: return null
            val lon = whereFile.getString("lon", null)?.toDoubleOrNull() ?: return null
            return Pos(lat, lon, whereFile.getFloat("acc", -1f).takeIf { it >= 0 }, whereFile.getLong("time", 0))
        }
        set(v) = whereFile.edit().apply {
            if (v == null) clear()
            else putString("lat", v.lat.toString()).putString("lon", v.lon.toString()).putFloat("acc", v.acc ?: -1f).putLong("time", v.time)
        }.apply()

    private val leave = Saved("leave", Leave.serializer().nullable, null)
    /** The reminder that is set, also after its departure has left. */
    var reminder: Leave?
        get() = leave.get(reminderFile)
        set(v) = reminderFile.save(::changed) { if (v == null) remove("leave") else leave.put(this, v) }

    /** Whether the exact alarm permission was already explained, which happens only once. */
    var exactAsked: Boolean
        get() = reminderFile.getBoolean("exact_asked", false)
        set(v) = reminderFile.save(::changed) { putBoolean("exact_asked", v) }

    private val seen = Saved("seenAt", MapSerializer(String.serializer(), Long.serializer()), emptyMap())
    /** Alerts already notified about, with their last occurrence; null until the first check, which only records them. */
    var seenAlerts: Map<String, Long>?
        get() = if (alertFile.getBoolean("seeded", false)) seen.get(alertFile) else null
        set(v) = alertFile.edit().apply { if (v == null) clear() else seen.put(putBoolean("seeded", true), v) }.apply()
}

/** The app's store. */
val Context.store: Store by PerApp { c -> Store { c.getSharedPreferences(it, Context.MODE_PRIVATE) } }

/** Creates a value once per process, from the application's context. */
class PerApp<T : Any>(private val make: (Context) -> T) {
    @Volatile private var value: T? = null
    operator fun getValue(c: Context, p: KProperty<*>): T =
        value ?: synchronized(this) { value ?: make(c.applicationContext ?: c).also { value = it } }
}

/** Applies changes and reports them. Visible immediately, written to disk in the background. */
internal fun SharedPreferences.save(changed: () -> Unit, change: SharedPreferences.Editor.() -> Unit) {
    edit().apply(change).apply()
    changed()
}

/**
 * A JSON value stored under [key].
 *
 * The decoded value is cached until the stored text changes, as widgets read it on the main thread with every
 * redraw.
 */
internal class Saved<T>(private val key: String, private val type: KSerializer<T>, private val empty: T) {
    @Volatile private var last: Pair<String, T>? = null

    fun get(p: SharedPreferences): T {
        val raw = p.getString(key, null) ?: return empty
        last?.let { (r, v) -> if (r == raw) return v }
        val v = runCatching { json.decodeFromString(type, raw) }.getOrDefault(empty)
        last = raw to v
        return v
    }

    fun put(e: SharedPreferences.Editor, v: T) {
        e.putString(key, json.encodeToString(type, v))
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}
