package com.cineframe.app.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * All TMDB reads the app needs, translated into the small model types above.
 */
class CatalogRepository(
    private val client: TmdbClient,
    private val settings: SettingsStore,
) {

    suspend fun trending(page: Int = 1): List<MediaItem> =
        parseList(client.get("trending/all/week", mapOf("page" to "$page")).optJSONArray("results"))

    suspend fun popularMovies(page: Int = 1): List<MediaItem> =
        parseList(client.get("movie/popular", mapOf("page" to "$page")).optJSONArray("results"))

    suspend fun popularTv(page: Int = 1): List<MediaItem> =
        parseList(client.get("tv/popular", mapOf("page" to "$page")).optJSONArray("results"), defaultType = "tv")

    suspend fun topRatedMovies(page: Int = 1): List<MediaItem> =
        parseList(client.get("movie/top_rated", mapOf("page" to "$page")).optJSONArray("results"))

    suspend fun topRatedTv(page: Int = 1): List<MediaItem> =
        parseList(client.get("tv/top_rated", mapOf("page" to "$page")).optJSONArray("results"), defaultType = "tv")

    suspend fun discover(
        mediaType: String,
        genreId: Int?,
        page: Int = 1,
        originalLanguage: String? = null,
    ): List<MediaItem> {
        val params = mutableMapOf("page" to "$page", "sort_by" to "popularity.desc")
        if (genreId != null) params["with_genres"] = "$genreId"
        if (!originalLanguage.isNullOrBlank()) params["with_original_language"] = originalLanguage
        val path = if (mediaType == "tv") "discover/tv" else "discover/movie"
        return parseList(client.get(path, params).optJSONArray("results"), defaultType = mediaType)
    }

    suspend fun anime(page: Int = 1): List<MediaItem> {
        val tv = discover("tv", genreId = 16, page = page, originalLanguage = "ja")
        val movies = discover("movie", genreId = 16, page = page, originalLanguage = "ja")
        return (tv + movies).distinctBy { "${it.mediaType}-${it.id}" }
            .sortedByDescending { it.popularity }
    }

    suspend fun person(id: Int): PersonDetail {
        val json = client.get(
            "person/$id",
            mapOf("append_to_response" to "combined_credits"),
        )
        val filmography = parseList(
            json.optJSONObject("combined_credits")?.optJSONArray("cast")
        )
        return PersonDetail(
            id = json.optInt("id", id),
            name = json.optString("name"),
            profilePath = json.optStringOrNull("profile_path"),
            knownFor = json.optStringOrNull("known_for_department"),
            birthday = json.optStringOrNull("birthday"),
            placeOfBirth = json.optStringOrNull("place_of_birth"),
            biography = json.optString("biography"),
            filmography = filmography.sortedByDescending { it.popularity },
        )
    }

    suspend fun search(query: String, type: String, page: Int): CatalogPage {
        val endpoint = when (type) { "movie", "tv" -> type; else -> "multi" }
        val json = client.get("search/$endpoint", mapOf("query" to query, "page" to "$page", "include_adult" to "false"))
        return CatalogPage(parseList(json.optJSONArray("results"), if (endpoint == "tv") "tv" else "movie"),
            page < minOf(500, json.optInt("total_pages", page)))
    }

    suspend fun genres(mediaType: String): List<Genre> {
        val json = client.get("genre/$mediaType/list")
        return json.optJSONArray("genres").mapObjects {
            Genre(it.optInt("id"), it.optString("name"))
        }
    }

    suspend fun detail(item: MediaItem): MediaDetail {
        val type = if (item.isTv) "tv" else "movie"
        val append = if (item.isTv) {
            "aggregate_credits,videos,recommendations"
        } else {
            "credits,videos,recommendations"
        }
        val json = client.get("$type/${item.id}", mapOf("append_to_response" to append))

        val merged = item.copy(
            title = json.optString("title").ifBlank { json.optString("name") }.ifBlank { item.title },
            overview = json.optString("overview").ifBlank { item.overview },
            posterPath = json.optStringOrNull("poster_path") ?: item.posterPath,
            backdropPath = json.optStringOrNull("backdrop_path") ?: item.backdropPath,
            voteAverage = json.optDouble("vote_average", item.voteAverage),
            releaseDate = (json.optStringOrNull("release_date") ?: json.optStringOrNull("first_air_date")) ?: item.releaseDate,
            originalLanguage = json.optStringOrNull("original_language") ?: item.originalLanguage,
        )

        val genres = json.optJSONArray("genres").mapObjects {
            Genre(it.optInt("id"), it.optString("name"))
        }

        val cast = if (item.isTv) {
            json.optJSONObject("aggregate_credits")?.optJSONArray("cast").mapObjects { c ->
                CastMember(
                    id = c.optInt("id"),
                    name = c.optString("name"),
                    character = c.optJSONArray("roles")?.optJSONObject(0)?.optString("character"),
                    profilePath = c.optStringOrNull("profile_path"),
                )
            }
        } else {
            json.optJSONObject("credits")?.optJSONArray("cast").mapObjects { c ->
                CastMember(
                    id = c.optInt("id"),
                    name = c.optString("name"),
                    character = c.optStringOrNull("character"),
                    profilePath = c.optStringOrNull("profile_path"),
                )
            }
        }

        val videos = json.optJSONObject("videos")?.optJSONArray("results").mapObjects { v ->
            Video(v.optString("key"), v.optString("name"), v.optString("site"), v.optString("type"))
        }

        val recommendations = parseList(
            json.optJSONObject("recommendations")?.optJSONArray("results"),
            defaultType = type,
        ).filter { it.id != item.id }

        val seasons = json.optJSONArray("seasons").mapObjects { s ->
            Season(
                number = s.optInt("season_number"),
                name = s.optString("name"),
                episodeCount = s.optInt("episode_count"),
                posterPath = s.optStringOrNull("poster_path"),
            )
        }.filter { it.number > 0 }

        val runtime = if (item.isTv) {
            json.optJSONArray("episode_run_time")?.optInt(0)?.takeIf { it > 0 }
        } else {
            json.optInt("runtime").takeIf { it > 0 }
        }

        val nextEpisode = json.optJSONObject("next_episode_to_air")?.let { n ->
            NextEpisode(
                season = n.optInt("season_number"),
                episode = n.optInt("episode_number"),
                airDate = n.optStringOrNull("air_date"),
                name = n.optStringOrNull("name"),
            )
        }

        return MediaDetail(
            item = merged.copy(genreIds = genres.map { it.id }),
            genres = genres,
            tagline = json.optStringOrNull("tagline"),
            runtime = runtime,
            status = json.optStringOrNull("status"),
            seasons = seasons,
            nextEpisode = nextEpisode,
            lastAired = json.optJSONObject("last_episode_to_air")?.let { n -> NextEpisode(
                n.optInt("season_number"), n.optInt("episode_number"), n.optStringOrNull("air_date"), n.optStringOrNull("name")) },
            cast = cast.take(18),
            videos = videos,
            recommendations = recommendations.take(12),
        )
    }

    suspend fun episodes(tvId: Int, season: Int): List<Episode> {
        val json = client.get("tv/$tvId/season/$season")
        return json.optJSONArray("episodes").mapObjects { e ->
            Episode(
                number = e.optInt("episode_number"),
                name = e.optString("name"),
                overview = e.optString("overview"),
                stillPath = e.optStringOrNull("still_path"),
                runtime = e.optInt("runtime").takeIf { it > 0 },
                airDate = e.optStringOrNull("air_date"),
                voteAverage = e.optDouble("vote_average"),
            )
        }
    }

    fun posterUrl(path: String?, size: PosterSize = PosterSize.MEDIUM): String? = path?.let {
        "${IMAGE_BASE}/${if (settings.dataSaver) size.saver else size.full}$it"
    }

    fun backdropUrl(path: String?, size: String = "w780"): String? =
        path?.let { "$IMAGE_BASE/${if (settings.dataSaver) "w300" else size}$it" }

    fun profileUrl(path: String?): String? = path?.let { "$IMAGE_BASE/w185$it" }

    fun stillUrl(path: String?): String? = path?.let { "$IMAGE_BASE/w300$it" }

    enum class PosterSize(val full: String, val saver: String) {
        MEDIUM("w342", "w185"),
        LARGE("w500", "w342"),
    }

    private fun parseList(array: JSONArray?, defaultType: String = "movie"): List<MediaItem> = array.mapObjects { o ->
        val type = o.optString("media_type").ifBlank { defaultType }
        MediaItem(
            id = o.optInt("id"),
            mediaType = type,
            title = o.optString("title").ifBlank { o.optString("name") },
            overview = o.optString("overview"),
            posterPath = o.optStringOrNull("poster_path"),
            backdropPath = o.optStringOrNull("backdrop_path"),
            voteAverage = o.optDouble("vote_average", 0.0),
            releaseDate = o.optStringOrNull("release_date") ?: o.optStringOrNull("first_air_date"),
            genreIds = o.optJSONArray("genre_ids").toIntList(),
            popularity = o.optDouble("popularity", 0.0),
            originalLanguage = o.optStringOrNull("original_language"),
        )
    }.filter { it.id > 0 && (it.isTv || it.mediaType == "movie") && it.title.isNotBlank() }
        .distinctBy { it.mediaType to it.id }

    private companion object {
        const val IMAGE_BASE = "https://image.tmdb.org/t/p"
    }
}

private fun JSONArray?.toIntList(): List<Int> {
    if (this == null) return emptyList()
    return (0 until length()).map { optInt(it) }
}

private inline fun <T> JSONArray?.mapObjects(transform: (JSONObject) -> T): List<T> {
    if (this == null) return emptyList()
    val out = ArrayList<T>(length())
    for (i in 0 until length()) {
        optJSONObject(i)?.let { out.add(transform(it)) }
    }
    return out
}
