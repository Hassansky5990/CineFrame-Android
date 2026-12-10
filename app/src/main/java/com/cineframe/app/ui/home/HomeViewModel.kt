package com.cineframe.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cineframe.app.data.CatalogRepository
import com.cineframe.app.data.HistoryEntry
import com.cineframe.app.data.LibraryStore
import com.cineframe.app.data.MediaItem
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NewEpisodeItem(
    val item: MediaItem,
    val season: Int,
    val episode: Int,
    val title: String?,
)

data class Shelf(val title: String, val items: List<MediaItem>, val route: String? = null)

data class HomeState(
    val loading: Boolean = true,
    val error: String? = null,
    val hero: List<MediaItem> = emptyList(),
    val shelves: List<Shelf> = emptyList(),
    val continueWatching: List<HistoryEntry> = emptyList(),
    val becauseTitle: String? = null,
    val because: List<MediaItem> = emptyList(),
    val newEpisodes: List<NewEpisodeItem> = emptyList(),
    val watchlistCount: Int = 0,
)

class HomeViewModel(
    private val catalog: CatalogRepository,
    private val library: LibraryStore,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state

    init {
        load()
        viewModelScope.launch {
            library.history.collect { history ->
                _state.update { it.copy(continueWatching = history.take(12)) }
            }
        }
        viewModelScope.launch {
            library.watchlist.collect { list ->
                _state.update { it.copy(watchlistCount = list.size) }
            }
        }
    }

    fun load() {
        _state.update { it.copy(loading = it.hero.isEmpty(), error = null) }
        viewModelScope.launch {
            try {
                val trending = async { catalog.trending() }
                val movies = async { catalog.popularMovies() }
                val tv = async { catalog.popularTv() }
                val topRated = async { catalog.topRatedMovies() }
                val anime = async { catalog.anime() }
                val topTv = async { catalog.topRatedTv() }

                var firstError: Throwable? = null
                val trendingItems = runCatching { trending.await() }.getOrElse { firstError = it; emptyList() }
                val moviesItems = runCatching { movies.await() }.getOrElse { if (firstError == null) firstError = it; emptyList() }
                val tvItems = runCatching { tv.await() }.getOrElse { if (firstError == null) firstError = it; emptyList() }
                val topRatedItems = runCatching { topRated.await() }.getOrElse { if (firstError == null) firstError = it; emptyList() }
                val animeItems = runCatching { anime.await() }.getOrElse { if (firstError == null) firstError = it; emptyList() }
                val topTvItems = runCatching { topTv.await() }.getOrElse { if (firstError == null) firstError = it; emptyList() }
                val shelves = listOfNotNull(
                    Shelf("Trending this week", trendingItems, "trending").takeIf { it.items.isNotEmpty() },
                    Shelf("Popular movies", moviesItems, "movie").takeIf { it.items.isNotEmpty() },
                    Shelf("Series everyone's watching", tvItems, "tv").takeIf { it.items.isNotEmpty() },
                    Shelf("Anime picks", animeItems, "anime").takeIf { it.items.isNotEmpty() },
                    Shelf("Top rated films", topRatedItems, "top_movie").takeIf { it.items.isNotEmpty() },
                    Shelf("Top rated series", topTvItems, "top_tv").takeIf { it.items.isNotEmpty() },
                )
                if (shelves.isEmpty()) {
                    _state.update {
                        it.copy(
                            loading = false,
                            error = firstError?.message ?: "Couldn't load the catalog.",
                        )
                    }
                    return@launch
                }
                _state.update {
                    it.copy(
                        loading = false,
                        hero = trendingItems.filter { h -> !h.backdropPath.isNullOrBlank() }.take(5),
                        shelves = shelves,
                    )
                }
                loadBecauseYouWatched()
                loadNewEpisodes()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message ?: "Couldn't load the catalog.") }
            }
        }
    }

    private suspend fun loadBecauseYouWatched() {
        val anchor = library.history.value.firstOrNull() ?: return
        runCatching {
            val detail = catalog.detail(anchor.item)
            if (detail.recommendations.isNotEmpty()) {
                _state.update {
                    it.copy(becauseTitle = anchor.item.title, because = detail.recommendations)
                }
            }
        }
    }

    private suspend fun loadNewEpisodes() {
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        val found = mutableListOf<NewEpisodeItem>()
        for (entry in library.history.value.filter { it.item.isTv }.take(4)) {
            runCatching { catalog.detail(entry.item) }.getOrNull()?.nextEpisode?.let { ne ->
                val air = ne.airDate
                if (air != null && air <= today && ne.season > 0 && ne.episode > 0) {
                    found.add(NewEpisodeItem(entry.item, ne.season, ne.episode, ne.name))
                }
            }
        }
        if (found.isNotEmpty()) {
            _state.update { it.copy(newEpisodes = found) }
        }
    }

    fun dismissContinueWatching(entry: HistoryEntry) {
        library.removeHistory(entry.item.id, entry.item.mediaType)
    }
}
