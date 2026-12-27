package app.ontime.data

import android.content.Context
import android.location.Geocoder
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** An address with its position. */
data class FoundAddress(val text: String, val lat: Double, val lon: Double)

/** Looks up addresses with the phone's geocoder, as BKK's API only finds stops. */
object Addresses {
    /** Returns the matches in and around Budapest. Throws an IOException if the lookup is not available. */
    suspend fun find(c: Context, query: String): List<FoundAddress> = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) throw java.io.IOException("No geocoder")
        @Suppress("DEPRECATION") // The replacement requires Android 13
        Geocoder(c, Locale("hu", "HU")).getFromLocationName(query, 5, 47.15, 18.60, 47.80, 19.65).orEmpty()
            .filter { it.hasLatitude() && it.hasLongitude() }
            .map { FoundAddress(it.getAddressLine(0) ?: query, it.latitude, it.longitude) }
            .distinctBy { it.text }
    }
}
