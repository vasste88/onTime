package app.ontime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Verifies the dependencies between the packages described in the README. */
class AreasTest {
    /** Packages by layer; each may only use packages of earlier layers. */
    private val order = listOf(listOf("rules"), listOf("data", "bkk", "text"), listOf("notify"), listOf("home"), listOf("sync"), listOf("ui"))

    /** Classes of the root package that any layer may refer to, e.g. in an Intent. */
    private val entries = setOf(
        "R", "BuildConfig", "MainActivity", "SettingsActivity", "WidgetConfigActivity", "TapSyncActivity", "SyncShortcutActivity",
        "BoardWidget", "BoardWidgetReceiver", "RemindAction", "RefreshAction", "RefreshWorker", "TickReceiver", "ReminderReceiver",
        "RouteActivity", "PlaceWidget", "PlaceWidgetReceiver", "PlaceConfigActivity",
    )

    private val root = File("src/main/java/app/ontime")
    private fun imports(f: File) = f.readLines().filter { it.startsWith("import ") }.map { it.removePrefix("import ") }

    @Test fun `areas only use those above them`() {
        val wrong = order.flatMapIndexed { row, areas ->
            val allowed = order.take(row).flatten()
            areas.flatMap { area ->
                val files = File(root, area).listFiles().orEmpty()
                assertTrue(area, files.isNotEmpty())
                files.flatMap { f ->
                    imports(f).filter { it.startsWith("app.ontime.") }.map { it.removePrefix("app.ontime.") }
                        .filter { if ('.' in it) it.substringBefore('.') !in allowed else it !in entries }
                        .map { "$area/${f.name} uses $it" }
                }
            }
        }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test fun `every area is in the order`() =
        assertEquals(order.flatten().toSet(), root.listFiles().orEmpty().filter { it.isDirectory }.map { it.name }.toSet())

    @Test fun `the rules know nothing of Android`() {
        val wrong = File(root, "rules").listFiles().orEmpty().flatMap { f -> imports(f).filter { it.startsWith("android") || it == "app.ontime.R" }.map { "${f.name}: $it" } }
        assertEquals(emptyList<String>(), wrong)
    }

    /** Placed widgets, alarms and scheduled work refer to these classes by their full name. */
    @Test fun `what Android knows by name stays where it is`() {
        val here = root.listFiles().orEmpty().filter { it.isFile }.joinToString("\n") { it.readText() }
        (entries - "R" - "BuildConfig" + "ExactAlarmReceiver" + "OnTimeApp").forEach { assertTrue(it, Regex("class $it\\b").containsMatchIn(here)) }
    }
}
