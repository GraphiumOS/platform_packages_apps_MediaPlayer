package com.graphium.mediaplayer

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists resume playback positions, watch history, favorites, layout/sort preferences,
 * and player settings.
 */
object PlaybackStore {

    private const val PREFS = "graphium_media_player_prefs"
    private const val KEY_PROGRESS = "progress_json"
    private const val KEY_FAVORITES = "favorites_set"
    private const val KEY_GRID_MODE = "grid_mode"
    private const val KEY_SORT = "sort_order"
    private const val KEY_SPEED = "playback_speed"
    private const val KEY_BG_AUDIO = "background_audio"
    private const val KEY_LAST_URI = "last_played_uri"
    private const val KEY_LAST_TITLE = "last_played_title"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_DYNAMIC_COLOR = "dynamic_color"
    private const val KEY_AUTO_POPUP = "auto_popup_overlay"

    enum class MediaThemeMode(val label: String) {
        SYSTEM("System"),
        LIGHT("Light"),
        DARK("Dark"),
        AMOLED("AMOLED"),
    }

    data class WatchRecord(
        val uri: String,
        val title: String,
        val positionMs: Long,
        val durationMs: Long,
        val lastWatchedMs: Long,
    ) {
        val progressFraction: Float
            get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

        val isInProgress: Boolean
            get() = durationMs > 15_000L && positionMs > 3_000L && progressFraction < 0.95f
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ---- Resume Progress & Watch History ----

    @Synchronized
    fun saveProgress(context: Context, uri: Uri, title: String, positionMs: Long, durationMs: Long) {
        val uriStr = uri.toString()
        val now = System.currentTimeMillis()
        val map = loadProgressMap(context).toMutableMap()
        // If >= 95% watched, reset resume position to 0 while keeping it in Recent history
        val effectivePos = if (durationMs > 0L && positionMs >= (durationMs * 0.95).toLong()) 0L else positionMs.coerceAtLeast(0L)
        map[uriStr] = WatchRecord(
            uri = uriStr,
            title = title,
            positionMs = effectivePos,
            durationMs = durationMs.coerceAtLeast(0L),
            lastWatchedMs = now,
        )
        saveProgressMap(context, map)
        prefs(context).edit()
            .putString(KEY_LAST_URI, uriStr)
            .putString(KEY_LAST_TITLE, title)
            .apply()
    }

    @Synchronized
    fun getResumePosition(context: Context, uri: Uri): Long =
        loadProgressMap(context)[uri.toString()]?.positionMs ?: 0L

    @Synchronized
    fun getWatchRecord(context: Context, uri: Uri): WatchRecord? =
        loadProgressMap(context)[uri.toString()]

    @Synchronized
    fun getAllRecords(context: Context): List<WatchRecord> =
        loadProgressMap(context).values.sortedByDescending { it.lastWatchedMs }

    @Synchronized
    fun removeRecord(context: Context, uri: Uri) {
        val map = loadProgressMap(context).toMutableMap()
        if (map.remove(uri.toString()) != null) saveProgressMap(context, map)
    }

    fun getLastPlayed(context: Context): Pair<Uri, String>? {
        val p = prefs(context)
        val uriStr = p.getString(KEY_LAST_URI, null) ?: return null
        val title = p.getString(KEY_LAST_TITLE, null) ?: "Video"
        return Uri.parse(uriStr) to title
    }

    private fun loadProgressMap(context: Context): Map<String, WatchRecord> {
        val raw = prefs(context).getString(KEY_PROGRESS, null) ?: return emptyMap()
        val out = LinkedHashMap<String, WatchRecord>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val uri = o.optString("uri")
                if (uri.isEmpty()) continue
                out[uri] = WatchRecord(
                    uri = uri,
                    title = o.optString("title"),
                    positionMs = o.optLong("pos", 0L),
                    durationMs = o.optLong("dur", 0L),
                    lastWatchedMs = o.optLong("ts", 0L),
                )
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun saveProgressMap(context: Context, map: Map<String, WatchRecord>) {
        val trimmed = map.values.sortedByDescending { it.lastWatchedMs }.take(200)
        val arr = JSONArray()
        for (r in trimmed) {
            arr.put(
                JSONObject()
                    .put("uri", r.uri)
                    .put("title", r.title)
                    .put("pos", r.positionMs)
                    .put("dur", r.durationMs)
                    .put("ts", r.lastWatchedMs)
            )
        }
        prefs(context).edit().putString(KEY_PROGRESS, arr.toString()).apply()
    }

    // ---- Favorites ----

    fun isFavorite(context: Context, uri: Uri): Boolean =
        getFavorites(context).contains(uri.toString())

    fun getFavorites(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()

    fun toggleFavorite(context: Context, uri: Uri): Boolean {
        val set = getFavorites(context).toMutableSet()
        val key = uri.toString()
        val added = if (set.contains(key)) { set.remove(key); false } else { set.add(key); true }
        prefs(context).edit().putStringSet(KEY_FAVORITES, set).apply()
        return added
    }

    // ---- UI & Player Preferences ----

    fun isGridMode(context: Context): Boolean = prefs(context).getBoolean(KEY_GRID_MODE, true)

    fun setGridMode(context: Context, grid: Boolean) {
        prefs(context).edit().putBoolean(KEY_GRID_MODE, grid).apply()
    }

    fun getSortOrder(context: Context): SortOrder {
        val name = prefs(context).getString(KEY_SORT, SortOrder.DATE_DESC.name)
        return SortOrder.values().firstOrNull { it.name == name } ?: SortOrder.DATE_DESC
    }

    fun setSortOrder(context: Context, order: SortOrder) {
        prefs(context).edit().putString(KEY_SORT, order.name).apply()
    }

    fun getPlaybackSpeed(context: Context): Float = prefs(context).getFloat(KEY_SPEED, 1.0f)

    fun setPlaybackSpeed(context: Context, speed: Float) {
        prefs(context).edit().putFloat(KEY_SPEED, speed).apply()
    }

    fun isBackgroundAudioEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_BG_AUDIO, false)

    fun setBackgroundAudioEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_BG_AUDIO, enabled).apply()
    }

    fun getThemeMode(context: Context): MediaThemeMode {
        val name = prefs(context).getString(KEY_THEME_MODE, MediaThemeMode.SYSTEM.name)
        return MediaThemeMode.entries.firstOrNull { it.name == name } ?: MediaThemeMode.SYSTEM
    }

    fun setThemeMode(context: Context, mode: MediaThemeMode) {
        prefs(context).edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun isDynamicColorEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DYNAMIC_COLOR, false)

    fun setDynamicColorEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
    }

    fun isAutoPopupEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_POPUP, false)

    fun setAutoPopupEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_POPUP, enabled).apply()
    }
}
