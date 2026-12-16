package com.cineframe.app.data

import org.json.JSONObject

/**
 * Portable backup of everything the app keeps on this device except secrets.
 * The payload is the raw stored JSON, so a restore cannot silently reinterpret
 * older entries: the same readers that load the app load the backup.
 *
 * The TMDB API key is deliberately excluded; a backup file may be shared.
 */
object Backup {

    const val VERSION = 1
    private const val APP = "CineFrame"

    fun encode(library: LibraryStore, settings: SettingsStore, lab: LabStore): String = JSONObject().apply {
        put("app", APP)
        put("version", VERSION)
        put("exportedAt", System.currentTimeMillis())
        put("library", library.backupJson())
        put("lab", lab.backupJson())
        put("settings", JSONObject().apply {
            put("tastes", settings.tastes.joinToString(","))
            put("audioTrack", settings.audioTrack.key)
            put("subtitleTrack", settings.subtitleTrack.key)
        })
    }.toString(2)

    /**
     * Applies a backup and reports whether it was one. State that fails to
     * parse is left untouched rather than cleared.
     */
    fun decode(text: String, library: LibraryStore, settings: SettingsStore, lab: LabStore): Boolean {
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return false
        if (root.optString("app") != APP) return false
        if (root.optInt("version", 0) > VERSION) return false
        root.optJSONObject("library")?.let(library::restoreBackup)
        root.optString("lab").takeIf { it.isNotBlank() }?.let(lab::restore)
        root.optJSONObject("settings")?.let { saved ->
            settings.tastes = saved.optString("tastes").split(',').filter { it.isNotBlank() }.toSet()
            settings.audioTrack = AudioTrack.fromKey(saved.optString("audioTrack"))
            settings.subtitleTrack = SubtitleTrack.fromKey(saved.optString("subtitleTrack"))
        }
        return true
    }
}
