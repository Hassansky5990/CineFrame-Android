package com.cineframe.app.data

import android.content.Context
import com.cineframe.app.BuildConfig

/**
 * Small key-value store for user preferences. Everything lives on-device;
 * nothing here ever leaves the phone.
 */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("cineframe_settings", Context.MODE_PRIVATE)

    var apiKey: String
        get() = prefs.getString(KEY_API_KEY, null)?.takeIf { it.isNotBlank() }
            ?: BuildConfig.TMDB_API_KEY
        set(value) = prefs.edit().putString(KEY_API_KEY, value.trim()).apply()

    /** Optional override for self-hosted TMDB proxies. Blank means TMDB directly. */
    var apiBaseUrl: String
        get() = prefs.getString(KEY_API_BASE, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_API_BASE, value.trim().trimEnd('/')).apply()

    var dataSaver: Boolean
        get() = prefs.getBoolean(KEY_DATA_SAVER, false)
        set(value) = prefs.edit().putBoolean(KEY_DATA_SAVER, value).apply()

    var autoplayNext: Boolean
        get() = prefs.getBoolean(KEY_AUTOPLAY_NEXT, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTOPLAY_NEXT, value).apply()

    var onboardingDone: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDED, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDED, value).apply()

    var notifAsked: Boolean
        get() = prefs.getBoolean(KEY_NOTIF_ASKED, false)
        set(value) = prefs.edit().putBoolean(KEY_NOTIF_ASKED, value).apply()

    val isConfigured: Boolean
        get() = apiKey.isNotBlank() || apiBaseUrl.isNotBlank()

    val usesProxy: Boolean
        get() = apiBaseUrl.isNotBlank() && !apiBaseUrl.contains("api.themoviedb.org")

    fun clear() = prefs.edit().clear().apply()

    private companion object {
        const val KEY_API_KEY = "tmdb_api_key"
        const val KEY_API_BASE = "tmdb_api_base"
        const val KEY_DATA_SAVER = "data_saver"
        const val KEY_AUTOPLAY_NEXT = "autoplay_next"
        const val KEY_ONBOARDED = "onboarded"
        const val KEY_NOTIF_ASKED = "notif_asked"
    }
}
