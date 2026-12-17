package com.cineframe.app.data

import android.content.Context
import androidx.compose.runtime.Immutable
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

@Immutable
data class ProviderStat(
    val ok: Int = 0,
    val bad: Int = 0,
    val consecutiveBad: Int = 0,
    val lastLatencyMs: Long = 0,
)

/**
 * Provider stats are scoped per audio track: a dub failing on a server must
 * not demote that server for the original track.
 */
internal fun statsKey(kind: PlaybackKind, audio: AudioTrack, provider: String): String =
    "${kind.storageKey}:${audio.key}:$provider"

/**
 * 1.x stored stats as `${kind}:${provider}`. Those numbers all describe the
 * original track, so legacy keys migrate there instead of being dropped.
 */
internal fun migrateStatsKey(key: String): String {
    val parts = key.split(':')
    val legacy = parts.size == 2 && PlaybackKind.entries.any { it.storageKey == parts[0] }
    return if (legacy) "${parts[0]}:${AudioTrack.Original.key}:${parts[1]}" else key
}

/**
 * On-device library: watchlist, continue-watching history, recent searches and
 * per-provider health. Stored as JSON in SharedPreferences so it survives
 * restarts without pulling in a database dependency.
 */
class LibraryStore(context: Context) {

    private val prefs = context.getSharedPreferences("cineframe_library", Context.MODE_PRIVATE)

    /**
     * JSON serialization and disk writes run on one background thread. A burst
     * of progress saves coalesces to the latest value per key, so playback
     * never blocks a frame writing history to disk.
     */
    private val writer = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "cineframe-library").apply { isDaemon = true }
    }
    private val writeLock = Any()
    private val pendingWrites = LinkedHashMap<String, () -> String>()
    private var clearPending = false
    private var drainScheduled = false

    private val _watchlist = MutableStateFlow(loadWatchlist())
    val watchlist: StateFlow<List<MediaItem>> = _watchlist

    private val _history = MutableStateFlow(loadHistory())
    val history: StateFlow<List<HistoryEntry>> = _history

    private val _recentSearches = MutableStateFlow(loadSearches())
    val recentSearches: StateFlow<List<String>> = _recentSearches

    /** True when legacy keys were rewritten during load, so the map is saved once. */
    private var statsMigrated = false

    private var stats: MutableMap<String, ProviderStat> = loadStats()

    init { if (statsMigrated) saveStats() }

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
        enqueueWrite(KEY_SEARCHES) { JSONArray(next).toString() }
    }

    fun clearSearches() {
        _recentSearches.value = emptyList()
        enqueueWrite(KEY_SEARCHES) { "[]" }
    }

    // ---- User ratings (thumbs) ----

    fun userRating(id: Int, mediaType: String): Int = ratings["${mediaType}_$id"] ?: 0

    fun setUserRating(id: Int, mediaType: String, value: Int) {
        val key = "${mediaType}_$id"
        if (value == 0) ratings.remove(key) else ratings[key] = value
        saveRatings()
    }

    // ---- Provider health ----

    internal fun stat(provider: String, kind: PlaybackKind, audio: AudioTrack = AudioTrack.Original): ProviderStat =
        stats[statsKey(kind, audio, provider)] ?: ProviderStat()

    internal fun noteProvider(provider: String, kind: PlaybackKind, audio: AudioTrack, ok: Boolean, latencyMs: Long = 0) {
        val key = statsKey(kind, audio, provider)
        val s = stats[key] ?: ProviderStat()
        stats[key] = if (ok) {
            s.copy(ok = s.ok + 1, consecutiveBad = 0, lastLatencyMs = latencyMs.takeIf { it > 0 } ?: s.lastLatencyMs)
        } else {
            s.copy(bad = s.bad + 1, consecutiveBad = s.consecutiveBad + 1)
        }
        saveStats()
    }

    /**
     * Writes a completed lab run in one pass. Fast and slow results count as
     * confirmed playback with their measured start time; failures demote the
     * provider. A single write keeps a run all-or-nothing on disk.
     */
    internal fun applyLabResults(kind: PlaybackKind, audio: AudioTrack, results: List<LabResult>) {
        results.forEach { result ->
            val key = statsKey(kind, audio, result.provider)
            val current = stats[key] ?: ProviderStat()
            stats[key] = if (result.outcome.confirmed) {
                current.copy(
                    ok = current.ok + 1,
                    consecutiveBad = 0,
                    lastLatencyMs = result.latencyMs.takeIf { it > 0 } ?: current.lastLatencyMs,
                )
            } else {
                current.copy(bad = current.bad + 1, consecutiveBad = current.consecutiveBad + 1)
            }
        }
        saveStats()
    }

    fun clearProviderStats() {
        stats = mutableMapOf()
        saveStats()
    }

    fun clearAll() {
        _watchlist.value = emptyList()
        _history.value = emptyList()
        _recentSearches.value = emptyList()
        stats = mutableMapOf()
        ratings = mutableMapOf()
        synchronized(writeLock) {
            pendingWrites.clear()
            clearPending = true
            if (!drainScheduled) {
                drainScheduled = true
                writer.execute(::drainWrites)
            }
        }
    }

    // ---- Persistence ----

    private fun loadWatchlist(): List<MediaItem> = runCatching {
        val arr = JSONArray(prefs.getString(KEY_WATCHLIST, "[]"))
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(MediaItem::fromJson) }
    }.getOrDefault(emptyList())

    private fun saveWatchlist(items: List<MediaItem>) {
        enqueueWrite(KEY_WATCHLIST) { JSONArray(items.map { it.toJson() }).toString() }
    }

    private fun loadHistory(): List<HistoryEntry> = runCatching {
        val arr = JSONArray(prefs.getString(KEY_HISTORY, "[]"))
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(HistoryEntry::fromJson) }
    }.getOrDefault(emptyList())

    private fun saveHistory(entries: List<HistoryEntry>) {
        enqueueWrite(KEY_HISTORY) { JSONArray(entries.map { it.toJson() }).toString() }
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
            val normalized = migrateStatsKey(key)
            if (normalized != key) statsMigrated = true
            map[normalized] = ProviderStat(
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
        val snapshot = ratings.toMap()
        enqueueWrite(KEY_RATINGS) {
            JSONObject().also { obj -> snapshot.forEach { (key, value) -> obj.put(key, value) } }.toString()
        }
    }

    private fun saveStats() {
        val snapshot = stats.toMap()
        enqueueWrite(KEY_STATS) {
            JSONObject().also { obj ->
                snapshot.forEach { (key, s) ->
                    obj.put(key, JSONObject().apply {
                        put("ok", s.ok); put("bad", s.bad)
                        put("consecutiveBad", s.consecutiveBad)
                        put("lastLatencyMs", s.lastLatencyMs)
                    })
                }
            }.toString()
        }
    }

    /** Queue a JSON snapshot; the supplier runs on the writer thread. */
    private fun enqueueWrite(key: String, value: () -> String) = synchronized(writeLock) {
        pendingWrites[key] = value
        if (!drainScheduled) {
            drainScheduled = true
            writer.execute(::drainWrites)
        }
    }

    private fun drainWrites() {
        while (true) {
            val (batch, clear) = synchronized(writeLock) {
                if (pendingWrites.isEmpty() && !clearPending) {
                    drainScheduled = false
                    return
                }
                val copy = LinkedHashMap(pendingWrites)
                pendingWrites.clear()
                val shouldClear = clearPending
                clearPending = false
                copy to shouldClear
            }
            val editor = prefs.edit()
            if (clear) editor.clear()
            batch.forEach { (key, value) ->
                runCatching(value).getOrNull()?.let { editor.putString(key, it) }
            }
            editor.apply()
        }
    }

    // ---- Backup ----

    /**
     * Raw persisted entries, so a restore reads back exactly what the app
     * wrote. Secrets live in SettingsStore and are never included.
     */
    internal fun backupJson(): JSONObject = JSONObject().also { root ->
        BACKUP_KEYS.forEach { key -> prefs.getString(key, null)?.let { root.put(key, it) } }
    }

    /**
     * Restores on the writer thread: pending saves are dropped first, so an
     * older in-flight snapshot can never overwrite the restored library.
     */
    internal fun restoreBackup(root: JSONObject) {
        writer.execute {
            synchronized(writeLock) { pendingWrites.clear() }
            prefs.edit().apply {
                BACKUP_KEYS.forEach { key ->
                    if (root.has(key)) putString(key, root.optString(key)) else remove(key)
                }
            }.apply()
            _watchlist.value = loadWatchlist()
            _history.value = loadHistory()
            _recentSearches.value = loadSearches()
            stats = loadStats()
            ratings = loadRatings()
        }
    }

    private companion object {
        const val KEY_WATCHLIST = "watchlist"
        const val KEY_HISTORY = "history"
        const val KEY_SEARCHES = "searches"
        const val KEY_STATS = "provider_stats"
        const val KEY_RATINGS = "user_ratings"
        val BACKUP_KEYS = listOf(KEY_WATCHLIST, KEY_HISTORY, KEY_SEARCHES, KEY_STATS, KEY_RATINGS)
    }
}
