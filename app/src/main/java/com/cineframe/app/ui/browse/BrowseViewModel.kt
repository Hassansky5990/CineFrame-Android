package com.cineframe.app.ui.browse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cineframe.app.data.CatalogRepository
import com.cineframe.app.data.Genre
import com.cineframe.app.data.MediaItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BrowseState(
    val title: String,
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val items: List<MediaItem> = emptyList(),
    val page: Int = 1,
    val hasMore: Boolean = true,
    val genres: List<Genre> = emptyList(),
    val selectedGenreId: Int? = null,
)

class BrowseViewModel(
    private val catalog: CatalogRepository,
    private val mode: String,
) : ViewModel() {

    private val _state = MutableStateFlow(BrowseState(title = titleFor(mode)))
    val state: StateFlow<BrowseState> = _state

    private var requestId = 0

    init {
        if (mode == "movie" || mode == "tv") {
            viewModelScope.launch {
                runCatching { catalog.genres(mode) }
                    .onSuccess { genres -> _state.update { it.copy(genres = genres) } }
            }
        }
        load(reset = true)
    }

    fun selectGenre(genreId: Int?) {
        if (_state.value.selectedGenreId == genreId) return
        _state.update { it.copy(selectedGenreId = genreId) }
        load(reset = true)
    }

    fun retry() = load(reset = _state.value.items.isEmpty())

    fun loadMore() {
        val s = _state.value
        if (s.loading || s.loadingMore || !s.hasMore || s.error != null) return
        load(reset = false)
    }

    private fun load(reset: Boolean) {
        val id = ++requestId
        if (reset) {
            _state.update { it.copy(loading = true, error = null, items = emptyList(), page = 1) }
        } else {
            _state.update { it.copy(loadingMore = true) }
        }
        val page = if (reset) 1 else _state.value.page + 1
        val genreId = _state.value.selectedGenreId
        viewModelScope.launch {
            try {
                val fetched = when (mode) {
                    "movie" -> catalog.discover("movie", genreId, page)
                    "tv" -> catalog.discover("tv", genreId, page)
                    "top_movie" -> catalog.topRatedMovies(page)
                    "top_tv" -> catalog.topRatedTv(page)
                    "anime" -> catalog.anime(page)
                    else -> catalog.trending(page)
                }
                if (id != requestId) return@launch
                _state.update { s ->
                    val merged = if (reset) fetched
                    else (s.items + fetched).distinctBy { "${it.mediaType}-${it.id}" }
                    s.copy(
                        loading = false,
                        loadingMore = false,
                        items = merged,
                        page = page,
                        hasMore = page < 500 && fetched.isNotEmpty() && (reset || merged.size > s.items.size),
                        error = null,
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                if (id != requestId) return@launch
                _state.update { it.copy(loading = false, loadingMore = false, error = e.message ?: "Couldn't load this list.") }
            }
        }
    }

    companion object {
        fun titleFor(mode: String): String = when (mode) {
            "movie" -> "Popular movies"
            "tv" -> "Series everyone's watching"
            "top_movie" -> "Top rated films"
            "top_tv" -> "Top rated series"
            "anime" -> "Anime picks"
            else -> "Trending this week"
        }
    }
}
