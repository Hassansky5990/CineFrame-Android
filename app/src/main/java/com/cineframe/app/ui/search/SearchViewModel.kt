package com.cineframe.app.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cineframe.app.data.CatalogRepository
import com.cineframe.app.data.LibraryStore
import com.cineframe.app.data.MediaItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchState(
    val query: String = "",
    val activeQuery: String = "",
    val typeFilter: String = "all",    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val results: List<MediaItem> = emptyList(),
    val page: Int = 1,
    val hasMore: Boolean = false,
    val recent: List<String> = emptyList(),
    val submitted: Boolean = false,
)

class SearchViewModel(
    private val catalog: CatalogRepository,
    private val library: LibraryStore,
) : ViewModel() {

    private val _state = MutableStateFlow(SearchState())
    val state: StateFlow<SearchState> = _state

    private var debounceJob: Job? = null
    private var requestId = 0

    init {
        viewModelScope.launch {
            library.recentSearches.collect { recent -> _state.update { it.copy(recent = recent) } }
        }
    }

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query) }
        debounceJob?.cancel()
        if (query.isBlank()) {
            requestId++
            _state.update {
                it.copy(results = emptyList(), submitted = false, loading = false, loadingMore = false, activeQuery = "", error = null)
            }
            return
        }
        debounceJob = viewModelScope.launch {
            delay(350)
            search(query, reset = true, remember = false)
        }
    }

    fun submit() {
        val q = _state.value.query.trim()
        if (q.length < 2) return
        debounceJob?.cancel()
        library.addSearch(q)
        viewModelScope.launch { search(q, reset = true, remember = false) }
    }

    fun useRecent(query: String) {
        _state.update { it.copy(query = query) }
        debounceJob?.cancel()
        library.addSearch(query)
        viewModelScope.launch { search(query, reset = true, remember = false) }
    }

    fun loadMore() {
        val s = _state.value
        if (s.loading || s.loadingMore || !s.hasMore || s.activeQuery.isBlank()) return
        viewModelScope.launch { search(s.activeQuery, reset = false, remember = false) }
    }

    fun onTypeFilter(filter: String) {
        _state.update { it.copy(typeFilter = filter) }
    }

    fun clearRecent() = library.clearSearches()

    private suspend fun search(query: String, reset: Boolean, remember: Boolean) {
        val id = ++requestId
        if (reset) {
            _state.update {
                it.copy(loading = true, error = null, results = emptyList(), page = 1, submitted = true, activeQuery = query)
            }
        } else {
            _state.update { it.copy(loadingMore = true) }
        }
        val nextPage = if (reset) 1 else _state.value.page + 1
        try {
            val results = catalog.search(query, nextPage)
            if (id != requestId) return
            _state.update { s ->
                val merged = if (reset) results else (s.results + results).distinctBy { "${it.mediaType}-${it.id}" }
                s.copy(
                    loading = false,
                    loadingMore = false,
                    results = merged,
                    page = nextPage,
                    hasMore = results.isNotEmpty(),
                    error = null,
                )
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            if (id != requestId) return
            _state.update { it.copy(loading = false, loadingMore = false, error = e.message ?: "Search failed.") }
        }
    }
}
