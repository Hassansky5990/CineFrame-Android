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

/** Pick the first real shelf as Featured art; For you is a list and never blocks the hero. */
internal fun pickCover(current: List<MediaItem>, route: String, items: List<MediaItem>): List<MediaItem> {
    if (current.isNotEmpty() || route == "foryou") return current
    return items.filter { it.backdropPath != null }.take(5).ifEmpty { items.take(5) }
}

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

class HomeViewModel(private val catalog: CatalogRepository, private val library: LibraryStore,
    private val settings: SettingsStore) : ViewModel() {
    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state
    private var fetchJob: Job? = null
    private var historyJob: Job? = null
    private val sections = linkedMapOf("foryou" to "For you", "trending" to "Trending this week", "movie" to "Popular films",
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
        val tastes = Tastes.byKeys(settings.tastes)
        if (tastes.isEmpty()) byRoute.remove("foryou")
        _state.update { it.copy(loading = old.isEmpty(), error = null, shelves = sections.keys.mapNotNull(byRoute::get)) }
        fetchJob = viewModelScope.launch(if (fresh) FreshCatalog() else EmptyCoroutineContext) {
            var error: String? = null
            var received = false
            val sources = buildMap<String, suspend () -> List<MediaItem>> {
                if (tastes.isNotEmpty()) put("foryou") { forYou(tastes) }
                put("trending") { catalog.trending() }
                put("movie") { catalog.popularMovies() }
                put("tv") { catalog.popularTv() }
                put("anime") { catalog.anime() }
                put("top_movie") { catalog.topRatedMovies() }
                put("top_tv") { catalog.topRatedTv() }
            }
            loadShelves(sources, onShelf = { route, items ->
                if (items.isNotEmpty()) {
                    byRoute[route] = Shelf(sections.getValue(route), items, route)
                    val shelves = sections.keys.mapNotNull(byRoute::get)
                    // Keep a cover still while the viewer reads it; later shelves fill in below.
                    // For you arrives first sometimes but is a list, not a cover, so it never sets the hero.
                    val cover = pickCover(state.value.hero, route, items)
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

    /**
     * Blend up to four taste queries round-robin, so one prolific genre cannot
     * fill the whole shelf. A failed query is skipped instead of failing the shelf.
     */
    private suspend fun forYou(tastes: List<Taste>): List<MediaItem> = coroutineScope {
        val lists = tastes.take(4).map { taste ->
            async {
                try {
                    catalog.discover(taste.mediaType, taste.genreId, originalLanguage = taste.originalLanguage)
                } catch (e: CancellationException) { throw e } catch (_: Exception) { emptyList() }
            }
        }.awaitAll().filter { it.isNotEmpty() }
        buildList {
            var rank = 0
            while (lists.any { rank < it.size }) {
                lists.forEach { list -> list.getOrNull(rank)?.let(::add) }
                rank++
                if (size >= 20) break
            }
        }.distinctBy { it.mediaType to it.id }.take(20)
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
