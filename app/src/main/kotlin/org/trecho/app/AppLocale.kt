package org.trecho.app

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import android.telephony.TelephonyManager
import java.util.Locale

/**
 * Per-app language without AppCompat.
 * - Android 13+: the platform LocaleManager (same setting as Settings → Apps → Trecho → Language;
 *   the system recreates activities by itself).
 * - Android 10–12: the tag lives in our own prefs and every component wraps its base context.
 * null tag = follow the phone.
 */
object AppLocale {

    private const val PREFS = "trecho_locale"
    private const val KEY_TAG = "tag"
    private const val KEY_OFFER_DISMISSED = "offer_dismissed"

    fun current(context: Context): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val list = context.getSystemService(LocaleManager::class.java).applicationLocales
            if (list.isEmpty) null else list[0].toLanguageTag()
        } else {
            prefs(context).getString(KEY_TAG, null)
        }

    fun set(activity: Activity, tag: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.getSystemService(LocaleManager::class.java).applicationLocales =
                if (tag == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            prefs(activity).edit().putString(KEY_TAG, tag).commit()
            // wrap() only sets the default when a tag exists; undo it when going back to the phone's.
            if (tag == null) Locale.setDefault(systemLocale())
            activity.recreate()
        }
    }

    /** Country of the SIM, else of the network; null without telephony. No permission needed. */
    fun regionCountry(context: Context): String? {
        val tm = context.getSystemService(TelephonyManager::class.java) ?: return null
        return runCatching { tm.simCountryIso }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: runCatching { tm.networkCountryIso }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    /** The phone's own language, ignoring any per-app choice. */
    fun systemLocale(): Locale = Resources.getSystem().configuration.locales[0] ?: Locale.getDefault()

    fun isOfferDismissed(context: Context): Boolean = prefs(context).getBoolean(KEY_OFFER_DISMISSED, false)

    fun dismissOffer(context: Context) {
        prefs(context).edit().putBoolean(KEY_OFFER_DISMISSED, true).apply()
    }

    /** A string from [resId] rendered in [tag], whatever the current app language is. */
    fun stringIn(context: Context, tag: String, resId: Int): String {
        val config = Configuration(context.resources.configuration)
        config.setLocales(LocaleList.forLanguageTags(tag))
        return context.createConfigurationContext(config).getString(resId)
    }

    /** attachBaseContext hook for Android 10–12; no-op on 13+ where the platform does it. */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val tag = prefs(base).getString(KEY_TAG, null) ?: return base
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(locale)) // also sets layout direction (Arabic → RTL)
        return base.createConfigurationContext(config)
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
