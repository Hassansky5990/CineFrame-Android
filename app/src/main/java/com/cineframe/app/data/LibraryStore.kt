package com.cineframe.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

data class ProviderStat(
    val ok: Int = 0,
    val bad: Int = 0,
    val consecutiveBad: Int = 0,
    val lastLatencyMs: Long = 0,
)

/**
 * On-device library: watchlist, continue-watching history, recent searches and
 * per-provider health. Stored as JSON in SharedPreferences so it survives
 * restarts without pulling in a database dependency.
 */
class LibraryStore(context: Context) {

    private val prefs = context.getSharedPreferences("cineframe_library", Context.MODE_PRIVATE)

    private val _watchlist = MutableStateFlow(loadWatchlist())
    val watchlist: StateFlow<List<MediaItem>> = _watchlist

    private val _history = MutableStateFlow(loadHistory())
    val history: StateFlow<List<HistoryEntry>> = _history

    private val _recentSearches = MutableStateFlow(loadSearches())
    val recentSearches: StateFlow<List<String>> = _recentSearches

    private var stats: MutableMap<String, ProviderStat> = loadStats()

    private var ratings: MutableMap<String, Int> = loadRatings()

    // ---- Watchlist ----

    fun isInWatchlist(id: Int, mediaType: String): Boolean =
        _watchlist.value.any { it.id == id && it.mediaType == mediaType }

    fun toggleWatchlist(item: MediaItem): Boolean {
        val current = _watchlist.value
        val exists = current.any { it.id == item.id && it.mediaType == item.mediaType }
        val next = if (exists) {
            current.filterNot { it.id == item.id && it.mediaType == item.mediaType }
        } else {
            listOf(item) + current
        }
        _watchlist.value = next
        saveWatchlist(next)
        return !exists
    }

    fun removeFromWatchlist(id: Int, mediaType: String) {
        val next = _watchlist.value.filterNot { it.id == id && it.mediaType == mediaType }
        _watchlist.value = next
        saveWatchlist(next)
    }

    // ---- Continue watching ----

    fun historyFor(id: Int, mediaType: String): HistoryEntry? =
        _history.value.firstOrNull { it.item.id == id && it.item.mediaType == mediaType }

    fun recordHistory(item: MediaItem, season: Int, episode: Int, progressSeconds: Int = 0, durationSeconds: Int = 0, episodeTitle: String? = null) {
        val entry = HistoryEntry(
            item = item,
            season = season,
            episode = episode,
            episodeTitle = episodeTitle,
            progressSeconds = progressSeconds,
            durationSeconds = durationSeconds,
            updatedAt = System.currentTimeMillis(),
        )
        val next = (listOf(entry) + _history.value.filterNot {
            it.item.id == item.id && it.item.mediaType == item.mediaType
        }).take(40)
        _history.value = next
        saveHistory(next)
    }

    fun updateProgress(id: Int, mediaType: String, season: Int, episode: Int, seconds: Int, duration: Int) {
        val current = _history.value
        val idx = current.indexOfFirst { it.item.id == id && it.item.mediaType == mediaType }
        if (idx < 0) return
        val old = current[idx]
        if (old.season != season || old.episode != episode) return
        val updated = old.copy(
            progressSeconds = seconds,
            durationSeconds = if (duration > 0) duration else old.durationSeconds,
            updatedAt = System.currentTimeMillis(),
        )
        val next = listOf(updated) + current.filterIndexed { i, _ -> i != idx }
        _history.value = next
        saveHistory(next)
    }

    fun setEpisodeTitle(id: Int, mediaType: String, season: Int, episode: Int, title: String?) {
        val current = _history.value
        val idx = current.indexOfFirst { it.item.id == id && it.item.mediaType == mediaType }
        if (idx < 0) return
        val old = current[idx]
        if (old.season != season || old.episode != episode || old.episodeTitle == title) return
        val next = current.toMutableList().also { it[idx] = old.copy(episodeTitle = title) }
        _history.value = next
        saveHistory(next)
    }

    fun removeHistory(id: Int, mediaType: String) {
        val next = _history.value.filterNot { it.item.id == id && it.item.mediaType == mediaType }
        _history.value = next
        saveHistory(next)
    }

    // ---- Recent searches ----

    fun addSearch(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        val current = _recentSearches.value
        val next = (listOf(q) + current.filterNot { it.equals(q, true) }).take(8)
        if (next == current) return
        _recentSearches.value = next
        prefs.edit().putString(KEY_SEARCHES, JSONArray(next).toString()).apply()
    }

    fun clearSearches() {
        _recentSearches.value = emptyList()
        prefs.edit().remove(KEY_SEARCHES).apply()
    }

    // ---- User ratings (thumbs) ----

    fun userRating(id: Int, mediaType: String): Int = ratings["${mediaType}_$id"] ?: 0

    fun setUserRating(id: Int, mediaType: String, value: Int) {
        val key = "${mediaType}_$id"
        if (value == 0) ratings.remove(key) else ratings[key] = value
        saveRatings()
    }

    // ---- Provider health ----

    internal fun stat(provider: String, kind: PlaybackKind): ProviderStat =
        stats["${kind.storageKey}:$provider"] ?: ProviderStat()

    internal fun noteProvider(provider: String, kind: PlaybackKind, ok: Boolean, latencyMs: Long = 0) {
        val s = stat(provider, kind)
        stats["${kind.storageKey}:$provider"] = if (ok) {
            s.copy(ok = s.ok + 1, consecutiveBad = 0, lastLatencyMs = latencyMs.takeIf { it > 0 } ?: s.lastLatencyMs)
        } else {
            s.copy(bad = s.bad + 1, consecutiveBad = s.consecutiveBad + 1)
        }
        saveStats()
    }

    fun clearProviderStats() {
        stats = mutableMapOf()
        saveStats()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
        _watchlist.value = emptyList()
        _history.value = emptyList()
        _recentSearches.value = emptyList()
        stats = mutableMapOf()
        ratings = mutableMapOf()
    }

    // ---- Persistence ----

    private fun loadWatchlist(): List<MediaItem> = runCatching {
        val arr = JSONArray(prefs.getString(KEY_WATCHLIST, "[]"))
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(MediaItem::fromJson) }
    }.getOrDefault(emptyList())

    private fun saveWatchlist(items: List<MediaItem>) {
        prefs.edit().putString(KEY_WATCHLIST, JSONArray(items.map { it.toJson() }).toString()).apply()
    }

    private fun loadHistory(): List<HistoryEntry> = runCatching {
        val arr = JSONArray(prefs.getString(KEY_HISTORY, "[]"))
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(HistoryEntry::fromJson) }
    }.getOrDefault(emptyList())

    private fun saveHistory(entries: List<HistoryEntry>) {
        prefs.edit().putString(KEY_HISTORY, JSONArray(entries.map { it.toJson() }).toString()).apply()
    }

    private fun loadSearches(): List<String> = runCatching {
        val arr = JSONArray(prefs.getString(KEY_SEARCHES, "[]"))
        (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
    }.getOrDefault(emptyList())

    private fun loadStats(): MutableMap<String, ProviderStat> = runCatching {
        val obj = JSONObject(prefs.getString(KEY_STATS, "{}") ?: "{}")
        val map = mutableMapOf<String, ProviderStat>()
        obj.keys().forEach { key ->
            val o = obj.optJSONObject(key) ?: return@forEach
            map[key] = ProviderStat(
                ok = o.optInt("ok"),
                bad = o.optInt("bad"),
                consecutiveBad = o.optInt("consecutiveBad"),
                lastLatencyMs = o.optLong("lastLatencyMs"),
            )
        }
        map
    }.getOrDefault(mutableMapOf())

    private fun loadRatings(): MutableMap<String, Int> = runCatching {
        val obj = JSONObject(prefs.getString(KEY_RATINGS, "{}") ?: "{}")
        val map = mutableMapOf<String, Int>()
        obj.keys().forEach { key -> map[key] = obj.optInt(key) }
        map
    }.getOrDefault(mutableMapOf())

    private fun saveRatings() {
        val obj = JSONObject()
        ratings.forEach { (key, value) -> obj.put(key, value) }
        prefs.edit().putString(KEY_RATINGS, obj.toString()).apply()
    }

    private fun saveStats() {
        val obj = JSONObject()
        stats.forEach { (key, s) ->
            obj.put(key, JSONObject().apply {
                put("ok", s.ok); put("bad", s.bad)
                put("consecutiveBad", s.consecutiveBad)
                put("lastLatencyMs", s.lastLatencyMs)
            })
        }
        prefs.edit().putString(KEY_STATS, obj.toString()).apply()
    }

    private companion object {
        const val KEY_WATCHLIST = "watchlist"
        const val KEY_HISTORY = "history"
        const val KEY_SEARCHES = "searches"
        const val KEY_STATS = "provider_stats"
        const val KEY_RATINGS = "user_ratings"
    }
}
