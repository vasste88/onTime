package app.ontime.text

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.annotation.RequiresApi
import java.util.Locale

/**
 * Manages the app's language: "hu" (default), "en", or "" for the system language.
 *
 * Android 13 and later store and apply a language per app. On older versions the choice is stored here and applied
 * through [wrap], which also applies the Hungarian default on all versions.
 */
object Lang {
    const val DEFAULT = "hu"
    val OPTIONS = listOf("", "hu", "en")

    private fun prefs(c: Context) = c.getSharedPreferences("lang", Context.MODE_PRIVATE)

    /** Language set for the app in the system (Android 13 and later), or null. */
    @RequiresApi(33)
    private fun system(c: Context): String? =
        c.getSystemService(LocaleManager::class.java).applicationLocales.takeIf { !it.isEmpty }?.get(0)?.language

    fun current(c: Context): String =
        if (Build.VERSION.SDK_INT >= 33) system(c) ?: if (prefs(c).getBoolean("followPhone", false)) "" else DEFAULT
        else prefs(c).getString("lang", DEFAULT) ?: DEFAULT

    fun set(c: Context, tag: String) {
        if (Build.VERSION.SDK_INT >= 33) {
            prefs(c).edit().putBoolean("followPhone", tag.isEmpty()).apply()
            c.getSystemService(LocaleManager::class.java).applicationLocales =
                if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            prefs(c).edit().putString("lang", tag).apply()
        }
    }

    /** Returns [c] in the selected language. */
    fun wrap(c: Context): Context {
        if (Build.VERSION.SDK_INT >= 33 && system(c) != null) return c
        val tag = current(c)
        if (tag.isEmpty()) return c
        val cfg = Configuration(c.resources.configuration)
        cfg.setLocale(Locale.forLanguageTag(tag))
        return c.createConfigurationContext(cfg)
    }
}
