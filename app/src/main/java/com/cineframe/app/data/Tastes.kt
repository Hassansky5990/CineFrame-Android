package com.cineframe.app.data

import androidx.compose.runtime.Immutable

/**
 * One taste chip on onboarding. Each maps to a real TMDB discover query, so
 * the For you shelf is built from the same catalog calls as every other one.
 */
@Immutable
data class Taste(
    val key: String,
    val label: String,
    val mediaType: String,
    val genreId: Int,
    val originalLanguage: String? = null,
)

object Tastes {
    val options: List<Taste> = listOf(
        Taste("action", "Action", "movie", 28),
        Taste("comedy", "Comedy", "movie", 35),
        Taste("drama", "Drama", "movie", 18),
        Taste("scifi", "Sci-fi", "movie", 878),
        Taste("thriller", "Thriller", "movie", 53),
        Taste("romance", "Romance", "movie", 10749),
        Taste("horror", "Horror", "movie", 27),
        Taste("crime", "Crime", "movie", 80),
        Taste("fantasy", "Fantasy", "movie", 14),
        Taste("anime", "Anime", "tv", 16, originalLanguage = "ja"),
    )

    fun byKey(key: String): Taste? = options.firstOrNull { it.key == key }

    fun byKeys(keys: Set<String>): List<Taste> = options.filter { it.key in keys }
}
