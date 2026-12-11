package com.cineframe.app.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cineframe.app.data.CatalogRepository
import com.cineframe.app.data.Episode
import com.cineframe.app.data.HistoryEntry
import com.cineframe.app.data.LibraryStore
import com.cineframe.app.data.MediaDetail
import com.cineframe.app.data.MediaItem
import com.cineframe.app.data.Season
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailState(
    val loading: Boolean = true,
    val error: String? = null,
    val detail: MediaDetail? = null,
    val inWatchlist: Boolean = false,
    val userRating: Int = 0,
    val history: HistoryEntry? = null,
    val seasons: List<Season> = emptyList(),
    val selectedSeason: Int = 1,
    val episodes: List<Episode> = emptyList(),
    val episodesLoading: Boolean = false,
    val episodesError: String? = null,
)

class DetailViewModel(
    private val catalog: CatalogRepository,
    private val library: LibraryStore,
    private val mediaType: String,
    private val id: Int,
) : ViewModel() {

    private val _state = MutableStateFlow(DetailState(userRating = library.userRating(id, mediaType)))
    val state: StateFlow<DetailState> = _state

    private val stub = MediaItem(id = id, mediaType = mediaType, title = "")

    init {
        load()
        viewModelScope.launch {
            library.watchlist.collect { list ->
                _state.update { it.copy(inWatchlist = list.any { m -> m.id == id && m.mediaType == mediaType }) }
            }
        }
        viewModelScope.launch {
            library.history.collect { list ->
                _state.update { it.copy(history = list.firstOrNull { h -> h.item.id == id && h.item.mediaType == mediaType }) }
            }
        }
    }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val detail = catalog.detail(stub)
                val seasons = detail.seasons
                val preferred = _state.value.history?.season?.takeIf { s -> seasons.any { it.number == s } }
                    ?: seasons.firstOrNull()?.number ?: 1
                _state.update {
                    it.copy(
                        loading = false,
                        detail = detail,
                        seasons = seasons,
                        selectedSeason = preferred,
                    )
                }
                if (mediaType == "tv" && seasons.isNotEmpty()) loadEpisodes(preferred)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message ?: "Couldn't load this title.") }
            }
        }
    }

    fun selectSeason(season: Int) {
        if (_state.value.selectedSeason == season && _state.value.episodes.isNotEmpty()) return
        _state.update { it.copy(selectedSeason = season) }
        loadEpisodes(season)
    }

    private fun loadEpisodes(season: Int) {
        _state.update { it.copy(episodesLoading = true, episodes = emptyList(), episodesError = null) }
        viewModelScope.launch {
            try {
                val eps = catalog.episodes(id, season)
                _state.update {
                    if (it.selectedSeason == season) it.copy(episodes = eps, episodesLoading = false, episodesError = null) else it
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    if (it.selectedSeason == season) {
                        it.copy(episodesLoading = false, episodesError = e.message ?: "Couldn't load episodes.")
                    } else it
                }
            }
        }
    }

    fun retryEpisodes() {
        loadEpisodes(_state.value.selectedSeason)
    }

    fun rate(value: Int) {
        val next = if (_state.value.userRating == value) 0 else value
        library.setUserRating(id, mediaType, next)
        _state.update { it.copy(userRating = next) }
    }

    fun toggleWatchlist(): Boolean {
        val detail = _state.value.detail ?: return false
        val added = library.toggleWatchlist(detail.item)
        _state.update { it.copy(inWatchlist = added) }
        return added
    }
}
