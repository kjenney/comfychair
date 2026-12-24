package sh.hnet.comfychair.civitai

import android.content.Context

/**
 * The Civitai tab's own settings, kept in the tab's prefs file: an optional civitai.com API key
 * and whether the feed may include NSFW content. The module owns them — the app knows only
 * [CivitaiScreen] — so they live apart from the app's own `AppSettings`.
 */
object CivitaiSettings {
    private const val PREFS_NAME = "CivitaiSettings"
    private const val KEY_API_KEY = "api_key"
    private const val KEY_INCLUDE_NSFW = "include_nsfw"

    /** What the settings hold; both default to the feed as it was before the settings existed. */
    data class Values(val apiKey: String = "", val includeNsfw: Boolean = false)

    fun load(context: Context): Values {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return Values(
            apiKey = prefs.getString(KEY_API_KEY, "").orEmpty(),
            includeNsfw = prefs.getBoolean(KEY_INCLUDE_NSFW, false),
        )
    }

    fun save(context: Context, values: Values) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_API_KEY, values.apiKey)
            .putBoolean(KEY_INCLUDE_NSFW, values.includeNsfw)
            .apply()
    }
}