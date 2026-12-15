package com.cineframe.app.data

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

@Immutable
data class MediaItem(
    val id: Int,
    val mediaType: String,          // "movie" | "tv" | "person"
    val title: String,
    val overview: String = "",
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val voteAverage: Double = 0.0,
    val releaseDate: String? = null,
    val genreIds: List<Int> = emptyList(),
    val popularity: Double = 0.0,
    val originalLanguage: String? = null,
) {
    val year: String? get() = releaseDate?.take(4)?.takeIf { it.length == 4 && it != "0000" }
    val isTv: Boolean get() = mediaType == "tv"

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("mediaType", mediaType)
        put("title", title)
        put("overview", overview)
        put("posterPath", posterPath ?: JSONObject.NULL)
        put("backdropPath", backdropPath ?: JSONObject.NULL)
        put("voteAverage", voteAverage)
        put("releaseDate", releaseDate ?: JSONObject.NULL)
        put("popularity", popularity)
        put("genreIds", JSONArray(genreIds))
        put("originalLanguage", originalLanguage ?: JSONObject.NULL)
    }

    companion object {
        fun fromJson(o: JSONObject): MediaItem = MediaItem(
            id = o.optInt("id"),
            mediaType = o.optString("mediaType", "movie"),
            title = o.optString("title"),
            overview = o.optString("overview"),
            posterPath = o.optStringOrNull("posterPath"),
            backdropPath = o.optStringOrNull("backdropPath"),
            voteAverage = o.optDouble("voteAverage", 0.0),
            releaseDate = o.optStringOrNull("releaseDate"),
            popularity = o.optDouble("popularity", 0.0),
            originalLanguage = o.optStringOrNull("originalLanguage"),
            genreIds = run {
                val arr = o.optJSONArray("genreIds")
                if (arr == null) emptyList() else (0 until arr.length()).map { arr.optInt(it) }
            },
        )
    }
}

@Immutable
data class Genre(val id: Int, val name: String)

@Immutable
data class CatalogPage(val items: List<MediaItem>, val hasMore: Boolean)

@Immutable
data class CastMember(
    val id: Int,
    val name: String,
    val character: String?,
    val profilePath: String?,
)

@Immutable
data class Video(val key: String, val name: String, val site: String, val type: String)

@Immutable
data class Season(val number: Int, val name: String, val episodeCount: Int, val posterPath: String?)

@Immutable
data class Episode(
    val number: Int,
    val name: String,
    val overview: String,
    val stillPath: String?,
    val runtime: Int?,
    val airDate: String?,
    val voteAverage: Double,
)

@Immutable
data class MediaDetail(
    val item: MediaItem,
    val genres: List<Genre> = emptyList(),
    val tagline: String? = null,
    val runtime: Int? = null,
    val status: String? = null,
    val seasons: List<Season> = emptyList(),
    val nextEpisode: NextEpisode? = null,
    val lastAired: NextEpisode? = null,
    val cast: List<CastMember> = emptyList(),
    val videos: List<Video> = emptyList(),
    val recommendations: List<MediaItem> = emptyList(),
) {
    val trailer: Video? get() = videos.firstOrNull { it.site == "YouTube" && it.type == "Trailer" }
        ?: videos.firstOrNull { it.site == "YouTube" }
}

@Immutable
data class HistoryEntry(
    val item: MediaItem,
    val season: Int = 1,
    val episode: Int = 0,
    val episodeTitle: String? = null,
    val progressSeconds: Int = 0,
    val durationSeconds: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val progressFraction: Float
        get() = if (durationSeconds > 0) (progressSeconds.toFloat() / durationSeconds).coerceIn(0f, 1f) else 0f

    fun toJson(): JSONObject = JSONObject().apply {
        put("item", item.toJson())
        put("season", season)
        put("episode", episode)
        put("episodeTitle", episodeTitle ?: JSONObject.NULL)
        put("progressSeconds", progressSeconds)
        put("durationSeconds", durationSeconds)
        put("updatedAt", updatedAt)
    }

    companion object {
        fun fromJson(o: JSONObject) = HistoryEntry(
            item = MediaItem.fromJson(o.getJSONObject("item")),
            season = o.optInt("season", 1),
            episode = o.optInt("episode", 0),
            episodeTitle = o.optStringOrNull("episodeTitle"),
            progressSeconds = o.optInt("progressSeconds", 0),
            durationSeconds = o.optInt("durationSeconds", 0),
            updatedAt = o.optLong("updatedAt", 0L),
        )
    }
}

@Immutable
data class NextEpisode(
    val season: Int,
    val episode: Int,
    val airDate: String?,
    val name: String?,
)

@Immutable
data class PersonDetail(
    val id: Int,
    val name: String,
    val profilePath: String?,
    val knownFor: String?,
    val birthday: String?,
    val placeOfBirth: String?,
    val biography: String,
    val filmography: List<MediaItem> = emptyList(),
)

internal fun JSONObject.optStringOrNull(key: String): String? =
    if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() && it != "null" }
