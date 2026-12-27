package app.ontime

import android.content.SharedPreferences
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import app.ontime.data.Store
import app.ontime.notify.Alarms
import app.ontime.notify.Reminders
import app.ontime.notify.Ring
import app.ontime.rules.Alert
import app.ontime.rules.Bkk
import app.ontime.rules.Board
import app.ontime.rules.Favorite
import app.ontime.rules.Kind
import app.ontime.rules.Leave
import app.ontime.rules.Line
import app.ontime.rules.Pass
import app.ontime.rules.Place
import app.ontime.rules.Pos
import app.ontime.rules.RawDep
import app.ontime.rules.StopDepartures
import app.ontime.rules.Vehicle
import app.ontime.sync.Phone
import app.ontime.sync.Syncer

/** Preferences kept in memory. */
private class MemoryFile(val values: MutableMap<String, Any?> = mutableMapOf()) : SharedPreferences {
    override fun getAll() = values
    override fun getString(key: String, def: String?) = values[key] as String? ?: def
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, def: Set<String>?) = values[key] as Set<String>? ?: def
    override fun getInt(key: String, def: Int) = values[key] as Int? ?: def
    override fun getLong(key: String, def: Long) = values[key] as Long? ?: def
    override fun getFloat(key: String, def: Float) = values[key] as Float? ?: def
    override fun getBoolean(key: String, def: Boolean) = values[key] as Boolean? ?: def
    override fun contains(key: String) = key in values
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
    override fun edit() = object : SharedPreferences.Editor {
        private val todo = mutableListOf<() -> Unit>()
        private fun put(key: String, v: Any?) = apply { todo += { if (v == null) values.remove(key) else values[key] = v } }
        override fun putString(key: String, v: String?) = put(key, v)
        override fun putStringSet(key: String, v: Set<String>?) = put(key, v)
        override fun putInt(key: String, v: Int) = put(key, v)
        override fun putLong(key: String, v: Long) = put(key, v)
        override fun putFloat(key: String, v: Float) = put(key, v)
        override fun putBoolean(key: String, v: Boolean) = put(key, v)
        override fun remove(key: String) = put(key, null)
        override fun clear() = apply { todo.add(0) { values.clear() } }
        override fun commit() = true.also { apply() }
        override fun apply() = todo.forEach { it() }
    }
}

private class FakeAlarms : Alarms {
    override val checks = listOf(600L, 240L)
    override var heldBack = false
    var set: Pair<Long, Long?>? = null
    override fun set(ringAt: Long, checkAt: Long?) { set = ringAt to checkAt }
    override fun cancel() { set = null }
}

/** A simulated BKK with one stop. */
private class OneStop : Bkk {
    var deps = listOf(RawDep(TRAM_4, "Jászai Mari tér", NOW + 600, true, 0, "BKK_3040", "trip"))
    var canceled = emptySet<String>()
    var down = false
    /** Holds back the answers until completed. */
    var hold: CompletableDeferred<Unit>? = null
    var vehicle: Vehicle? = Vehicle(listOf("Z", "A"), 0.0, NOW)
    override suspend fun departuresAt(stopId: String, quick: Boolean): StopDepartures {
        hold?.await()
        if (down) throw IOException("down")
        return StopDepartures(deps, 47.5, 19.1, canceled = canceled)
    }
    override suspend fun linePaths(line: Line): List<List<Pass>> = emptyList()
    override suspend fun routeAlerts(routes: Set<String>): Map<String, List<Alert>> = emptyMap()
    override suspend fun vehicle(trip: String): Vehicle? = if (down) throw IOException("down") else vehicle
}

/** The stored state with reminders and syncs, on a simulated phone and BKK. */
private class World {
    val files = mutableMapOf<String, MemoryFile>()
    var now = NOW
    val store = Store { files.getOrPut(it) { MemoryFile() } }
    val alarms = FakeAlarms()
    val rings = mutableListOf<Ring>()
    val reminders = Reminders(store, alarms, { _, r -> rings += r }, { now })

    val bkk = OneStop()

    /** Boards at the time of each redraw, and whether a vehicle was known. */
    val drawn = mutableListOf<Pair<Int, Boolean>>()
    val phone = object : Phone {
        override suspend fun position(): Pos? = null
        override suspend fun redraw() { drawn += store.known.boards.values.sumOf { it.deps.size } to store.known.vehicles.isNotEmpty() }
        override fun stripCards(): List<Favorite> = store.cards
        override fun announce(boards: Map<String, Board>) = Unit
        override fun reason(e: Throwable) = "failed"
        override fun direction(line: Line) = "somewhere"
    }
    val syncer = Syncer(store, reminders, phone, { bkk }, { now })

    init {
        store.choices.ownKey = "test"
        store.changeCards { listOf(FAV) }
    }
}

private val LEAVE = Leave(Kind.TRAM, "4", "Jászai Mari tér", "Blaha Lujza tér", "trip", NOW + 1800, walkS = 300, stopId = "A")

class StoreTest {
    @Test fun `a new process finds everything again`() = World().run {
        store.choices.setPlace(Place(Place.HOME, "Fő utca 1.", 47.5, 19.0))
        store.choices.setWidget(5, "A")
        store.position = Pos(47.5, 19.1, 20f, 123)
        store.reminder = LEAVE
        store.seenAlerts = mapOf("a" to NOW)
        val again = Store { files.getValue(it) }
        assertEquals(listOf(FAV), again.cards)
        assertEquals("Fő utca 1.", again.choices.place(Place.HOME)?.address)
        assertEquals("A", again.cardOf(5)?.id)
        assertEquals(Pos(47.5, 19.1, 20f, 123), again.position)
        assertEquals(LEAVE, again.reminder)
        assertEquals(mapOf("a" to NOW), again.seenAlerts)
    }

    @Test fun `changes are reported, the position is not`() = World().run {
        val n = store.changes.value
        store.position = Pos(47.5, 19.1)
        assertEquals(n, store.changes.value)
        store.choices.leadMin = 3
        assertTrue(store.changes.value > n)
        store.position = null
        assertNull(store.position)
    }

    @Test fun `an own key replaces the built-in one until it is cleared`() = World().run {
        assertEquals("test", store.choices.key)
        store.choices.ownKey = ""
        assertEquals(BuildConfig.BKK_KEY, store.choices.key)
    }
}

class RemindersTest {
    @Test fun `sets the alarm and the look-up before it`() = World().run {
        reminders.set(LEAVE)
        assertEquals(LEAVE.fireAt to LEAVE.fireAt - 600, alarms.set)
        reminders.toggle(LEAVE)
        assertNull(reminders.current)
        assertNull(alarms.set)
    }

    @Test fun `fires once, or later if the departure was delayed`() = World().run {
        reminders.set(LEAVE)
        now = LEAVE.fireAt
        reminders.follow(StopDepartures(listOf(RawDep(TRAM_4, "", LEAVE.t + 300, true, 300, tripId = "trip")), null, null), null)
        reminders.fire()
        assertTrue(rings.isEmpty())
        assertEquals(LEAVE.fireAt + 300, alarms.set?.first)
        now = LEAVE.fireAt + 300
        reminders.fire()
        reminders.fire()
        assertEquals(listOf(Ring.NOW), rings)
        assertNull(alarms.set)
    }

    @Test fun `rings early instead of late when Android could hold back the next alarm`() = World().run {
        reminders.set(LEAVE.copy(t = LEAVE.t + 300))
        now = LEAVE.fireAt
        alarms.heldBack = true
        reminders.fire()
        assertEquals(1, rings.size)
    }

    @Test fun `a changed lead time moves the reminder`() = World().run {
        reminders.set(LEAVE)
        reminders.setLeadMin(5)
        assertEquals(LEAVE.fireAt - 300, alarms.set?.first)
    }
}

class SyncerTest {
    @Test fun `new times are drawn before the vehicles arrive`() = runBlocking {
        World().run {
            syncer.refresh()
            assertEquals(listOf(1 to false, 1 to true), drawn)
            assertTrue(store.known.sync.okAt == NOW && !store.known.sync.busy)
        }
    }

    @Test fun `a failure keeps the times and the vehicle, and waits longer each time`() = runBlocking {
        World().run {
            syncer.refresh()
            bkk.down = true
            listOf(30L, 30L, 60L).forEach { now += it; assertTrue(syncer.due()); syncer.refresh(force = false) }
            now += 60
            assertFalse(syncer.due())
            now += 60
            assertTrue(syncer.due())
            assertEquals(1, store.known.boards.getValue("A").deps.size)
            assertEquals("failed", store.known.sync.error)
            assertTrue(store.known.vehicles.isNotEmpty())
        }
    }

    @Test fun `a cancelled sync stores nothing and lets the next one run`() = runBlocking {
        World().run {
            bkk.hold = CompletableDeferred()
            val job = launch { syncer.refresh() }
            repeat(5) { yield() }
            job.cancelAndJoin()
            assertTrue(store.known.boards.isEmpty())
            bkk.hold = null
            syncer.refresh()
            assertEquals(1, store.known.boards.getValue("A").deps.size)
        }
    }

    @Test fun `the reminder follows its departure, and ends when it is cancelled`() = runBlocking {
        World().run {
            reminders.set(LEAVE)
            syncer.refresh()
            assertEquals(NOW + 600, reminders.current?.t)
            bkk.deps = emptyList()
            bkk.canceled = setOf("trip")
            syncer.checkReminder()
            assertNull(reminders.current)
            assertEquals(listOf(Ring.CANCELLED), rings)
        }
    }

    @Test fun `a reminder cancelled during a sync stays cancelled`() = runBlocking {
        World().run {
            reminders.set(LEAVE)
            bkk.hold = CompletableDeferred()
            val job = launch { syncer.refresh() }
            repeat(5) { yield() }
            reminders.cancel()
            bkk.hold?.complete(Unit)
            job.join()
            assertNull(reminders.current)
            assertNull(alarms.set)
        }
    }

    @Test fun `a card removed during a sync stays removed`() = runBlocking {
        World().run {
            bkk.hold = CompletableDeferred()
            val job = launch { syncer.refresh() }
            repeat(5) { yield() }
            store.changeCards { emptyList() }
            bkk.hold?.complete(Unit)
            job.join()
            assertTrue(store.cards.isEmpty())
            assertTrue(store.known.facts.stops.isEmpty())
        }
    }
}
