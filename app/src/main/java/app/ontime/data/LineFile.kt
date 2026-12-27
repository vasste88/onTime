package app.ontime.data

import android.content.Context
import android.util.Log
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.ontime.BuildConfig
import app.ontime.rules.LineList
import app.ontime.rules.LineTable

/**
 * Loads and updates the line list ([LineTable]).
 *
 * The list is bundled as assets/lines.json. If an address is configured (ontime.linesUrl in gradle.properties), it
 * is checked weekly for a newer version, and the newer of the two is used.
 */
object LineFile {
    private const val FILE = "lines.json"
    private const val WEEK_MS = 7 * 24 * 3600_000L
    /** Minimum plausible length; shorter lists are rejected as incomplete. */
    private const val MIN_LINES = 200

    fun init(context: Context) {
        val c = context.applicationContext
        LineTable.source = { listOfNotNull(builtIn(c), downloaded(c)).maxByOrNull { it.date } }
    }

    private fun builtIn(c: Context) = LineTable.parse(c.assets.open(FILE).bufferedReader().use { it.readText() })

    private fun downloaded(c: Context): LineList? =
        File(c.filesDir, FILE).takeIf { it.exists() }?.let { f -> runCatching { LineTable.parse(f.readText()) }.getOrNull() }

    /** Checks for a newer list at most once a week. The current list is kept if anything fails. */
    suspend fun update(c: Context) {
        if (BuildConfig.LINES_URL.isBlank()) return
        val p = c.getSharedPreferences("lines", Context.MODE_PRIVATE)
        if (System.currentTimeMillis() - p.getLong("checked", 0) < WEEK_MS) return
        withContext(Dispatchers.IO) {
            try {
                val conn = URL(BuildConfig.LINES_URL).openConnection() as HttpURLConnection
                conn.connectTimeout = 10_000
                conn.readTimeout = 15_000
                val text = try {
                    if (conn.responseCode != 200) return@withContext
                    conn.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    conn.disconnect()
                }
                val new = LineTable.parse(text)
                p.edit().putLong("checked", System.currentTimeMillis()).apply()
                val now = listOfNotNull(builtIn(c), downloaded(c)).maxOf { it.date }
                if (new.lines.size < MIN_LINES || new.date <= now) return@withContext
                // Written to a temporary file and renamed, so that a partial file is never read
                val tmp = File(c.filesDir, "$FILE.new")
                tmp.writeText(text)
                if (tmp.renameTo(File(c.filesDir, FILE))) LineTable.use(new)
            } catch (e: java.io.IOException) {
                Log.i("OnTime", "No new line list: ${e.javaClass.simpleName}")
            } catch (e: IllegalArgumentException) { // Not valid JSON
                Log.w("OnTime", "Unreadable line list")
            }
        }
    }
}
