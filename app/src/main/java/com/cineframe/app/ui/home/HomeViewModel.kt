package com.cineframe.app.ui.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cineframe.app.data.*
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class NewEpisodeItem(val item: MediaItem, val season: Int, val episode: Int, val title: String?)
@Immutable
data class Shelf(val title: String, val items: List<MediaItem>, val route: String)

@Immutable
data class HomeState(
    val loading: Boolean = true,
    val error: String? = null,
    val hero: List<MediaItem> = emptyList(),
    val shelves: List<Shelf> = emptyList(),
    val continueWatching: List<HistoryEntry> = emptyList(),
    val becauseTitle: String? = null,
    val because: List<MediaItem> = emptyList(),
    val newEpisodes: List<NewEpisodeItem> = emptyList(),
)

/** Publish each successful shelf immediately. A failed shelf cannot cancel its siblings. */
internal suspend fun loadShelves(
    sources: Map<String, suspend () -> List<MediaItem>>,
    onShelf: (String, List<MediaItem>) -> Unit,
    onError: (Exception) -> Unit,
) = coroutineScope {
    sources.forEach { (route, fetch) -> launch {
        val items = try { fetch() } catch (e: CancellationException) { throw e }
        catch (e: Exception) { onError(e); return@launch }
        onShelf(route, items)
    } }
}

class HomeViewModel(private val catalog: CatalogRepository, private val library: LibraryStore) : ViewModel() {
    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state
    private var fetchJob: Job? = null
    private var historyJob: Job? = null
    private val sections = linkedMapOf("trending" to "Trending this week", "movie" to "Popular films",
        "tv" to "Popular series", "anime" to "Anime", "top_movie" to "Top rated films", "top_tv" to "Top rated series")

    init {
        fetch(fresh = false)
        viewModelScope.launch { library.history.collect { history ->
            _state.update { it.copy(continueWatching = history.take(12)) }
        } }
    }

    fun load() = fetch(fresh = true)

    suspend fun refresh() {
        load()
        fetchJob?.join()
    }

    private fun fetch(fresh: Boolean) {
        if (fetchJob?.isActive == true) return
        val old = state.value.shelves
        val byRoute = old.associateBy { it.route }.toMutableMap()
        _state.update { it.copy(loading = old.isEmpty(), error = null) }
        fetchJob = viewModelScope.launch(if (fresh) FreshCatalog() else EmptyCoroutineContext) {
            var error: String? = null
            var received = false
            loadShelves(mapOf(
                "trending" to { catalog.trending() }, "movie" to { catalog.popularMovies() },
                "tv" to { catalog.popularTv() }, "anime" to { catalog.anime() },
                "top_movie" to { catalog.topRatedMovies() }, "top_tv" to { catalog.topRatedTv() },
            ), onShelf = { route, items ->
                if (items.isNotEmpty()) {
                    byRoute[route] = Shelf(sections.getValue(route), items, route)
                    val shelves = sections.keys.mapNotNull(byRoute::get)
                    // Keep a cover still while the viewer reads it; later shelves fill in below.
                    val cover = if (received) state.value.hero else items.filter { it.backdropPath != null }
                        .take(5).ifEmpty { items.take(5) }
                    _state.update { it.copy(loading = false, shelves = shelves, hero = cover) }
                    received = true
                }
            }, onError = { if (error == null) error = it.message })
            _state.update { it.copy(loading = false,
                error = if (received) null else error ?: "No titles were returned. Try refreshing.") }
            if (received) {
                historyJob?.cancel()
                historyJob = viewModelScope.launch { loadFromHistory() }
            }
        }
    }

    private suspend fun loadFromHistory() {
        val history = library.history.value
        val window = AiringWindow.thisWeek()
        val anchor = history.firstOrNull()
        val seeds = (listOfNotNull(anchor) + history.filter { it.item.isTv }.take(4)).distinctBy { it.item.mediaType to it.item.id }
        // Up to five detail reads in parallel: the history strip should not wait
        // on a serial chain of TMDB round trips.
        val details = coroutineScope {
            seeds.map { entry ->
                async {
                    entry to try { catalog.detail(entry.item) } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { null }
                }
            }.awaitAll()
        }
        val episodes = mutableListOf<NewEpisodeItem>()
        var recommendations = emptyList<MediaItem>()
        details.forEach { (entry, detail) ->
            if (detail == null) return@forEach
            if (entry == anchor) recommendations = detail.recommendations
            window.unwatched(detail, entry)?.let { episodes += NewEpisodeItem(entry.item, it.season, it.episode, it.name) }
        }
        _state.update { it.copy(becauseTitle = anchor?.item?.title, because = recommendations, newEpisodes = episodes) }
    }
}
