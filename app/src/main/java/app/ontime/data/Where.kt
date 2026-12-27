package app.ontime.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import app.ontime.BuildConfig
import app.ontime.rules.POSITION_KEPT_S
import app.ontime.rules.Pos
import app.ontime.rules.ask

/**
 * Provides the phone's position through Android's LocationManager.
 *
 * With foreground access only, the position is available while an activity is visible: the app itself or
 * [TapSyncActivity]. Each position is stored and used by background syncs for up to 30 minutes. With background
 * access ([hasBackground], "full" version only) background syncs obtain it themselves.
 *
 * Sources in order: the system's last known position if at most 2 minutes old, the stored one if at most 2 minutes
 * old, a new fix (Android 11 and later, within [waitMs]), and finally the most recent of those available.
 */
object Where {
    private const val FRESH_MS = 2 * 60_000L
    private const val RECENT_MS = 5 * 60_000L
    private const val KEEP_MS = POSITION_KEPT_S * 1000

    private fun granted(c: Context, p: String) = c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    /** Whether foreground location is granted. */
    fun hasPermission(c: Context) =
        granted(c, Manifest.permission.ACCESS_FINE_LOCATION) || granted(c, Manifest.permission.ACCESS_COARSE_LOCATION)

    /** Whether location is both enabled by the user and permitted by Android. */
    fun on(c: Context) = c.store.choices.useLocation && hasPermission(c)

    /** Whether background location is granted ("full" version only). */
    fun hasBackground(c: Context) = BuildConfig.BACKGROUND_LOCATION && hasPermission(c) &&
        (Build.VERSION.SDK_INT < 29 || granted(c, Manifest.permission.ACCESS_BACKGROUND_LOCATION))

    /** Enables or disables location. Disabling also deletes the stored position. */
    fun use(c: Context, on: Boolean) {
        c.store.choices.useLocation = on
        if (!on) c.store.position = null
    }

    private fun save(c: Context, p: Pos) {
        if (!c.store.choices.useLocation) return // Location may have been disabled while waiting
        if (p.time > (c.store.position?.time ?: 0)) c.store.position = p
    }

    /**
     * Time of the last position in epoch seconds (0 = none) if it is only updated by opening the app or tapping a
     * widget; null if background syncs update it.
     */
    fun onTapOnly(c: Context): Long? = if (hasBackground(c)) null else (c.store.position?.time ?: 0) / 1000

    private fun Pos.within(ms: Long) = System.currentTimeMillis() - time < ms
    private fun Location.pos() = Pos(latitude, longitude, if (hasAccuracy()) accuracy else null, time)

    /** Returns the position; if none can be obtained, the stored one if at most 30 minutes old. */
    suspend fun current(c: Context, waitMs: Long = 10_000): Pos? {
        if (!on(c)) return null
        val kept = c.store.position?.takeIf { it.within(KEEP_MS) }
        val got = try {
            ask(c, kept, waitMs)
        } catch (e: SecurityException) {
            null // Permission revoked, or app in the background
        }
        got?.let { save(c, it) }
        if (!c.store.choices.useLocation) return null
        return listOfNotNull(got, kept).maxByOrNull { it.time }
    }

    /** Returns the current position for planning a route; null if it is unknown or more than 5 minutes old. */
    suspend fun recent(c: Context): Pos? = current(c)?.takeIf { it.within(RECENT_MS) }

    @SuppressLint("MissingPermission")
    private suspend fun ask(c: Context, kept: Pos?, waitMs: Long): Pos? {
        val lm = c.getSystemService(LocationManager::class.java) ?: return null
        val enabled = lm.getProviders(true)
        val last = enabled.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }?.pos()
        // Either is recent enough
        if (last?.within(FRESH_MS) == true || kept?.within(FRESH_MS) == true) return last
        if (Build.VERSION.SDK_INT < 30) return last
        val provider = listOf("fused", LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .firstOrNull { it in enabled } ?: return last
        return withTimeoutOrNull(waitMs) {
            suspendCancellableCoroutine<Location?> { cont ->
                val cancel = CancellationSignal()
                cont.invokeOnCancellation { cancel.cancel() }
                lm.getCurrentLocation(provider, cancel, c.mainExecutor) { cont.resume(it) }
            }
        }?.pos() ?: last
    }
}
