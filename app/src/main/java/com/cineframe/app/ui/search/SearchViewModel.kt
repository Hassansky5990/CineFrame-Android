package com.cineframe.app.ui.search

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cineframe.app.data.CatalogRepository
import com.cineframe.app.data.LibraryStore
import com.cineframe.app.data.MediaItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class SearchState(
    val query: String = "", val typeFilter: String = "all", val loading: Boolean = false,
    val loadingMore: Boolean = false, val error: String? = null,
    val results: List<MediaItem> = emptyList(), val page: Int = 0, val hasMore: Boolean = false,
    val recent: List<String> = emptyList(), val resultToken: Long = 0,
)

class SearchViewModel(private val catalog: CatalogRepository, private val library: LibraryStore) : ViewModel() {
    private val _state = MutableStateFlow(SearchState())
    val state: StateFlow<SearchState> = _state
    private var job: Job? = null

    init { viewModelScope.launch { library.recentSearches.collect { recent -> _state.update { it.copy(recent = recent) } } } }

    fun onQueryChange(query: String) {
        if (query == state.value.query) return
        reset(query, state.value.typeFilter, debounce = true)
    }

    fun onTypeFilter(type: String) {
        if (type != state.value.typeFilter) reset(state.value.query, type)
    }

    fun submit() {
        val s = state.value
        if (s.query.isBlank()) return
        rememberSearch(s.query)
        reset(s.query, s.typeFilter)
    }

    fun rememberSearch(query: String) = library.addSearch(query)
    fun useRecent(query: String) { rememberSearch(query); reset(query, state.value.typeFilter) }
    fun clearRecent() = library.clearSearches()

    private fun reset(query: String, type: String, debounce: Boolean = false) {
        job?.cancel()
        val current = state.value
        val keepResults = query.isNotBlank() && type == current.typeFilter && current.results.isNotEmpty()
        _state.update {
            it.copy(
                query = query,
                typeFilter = type,
                loading = query.isNotBlank(),
                loadingMore = false,
                error = null,
                results = if (keepResults) it.results else emptyList(),
                page = if (keepResults) it.page else 0,
                hasMore = if (keepResults) it.hasMore else false,
            )
        }
        if (query.isNotBlank()) job = viewModelScope.launch {
            if (debounce) delay(300)
            request(query.trim(), type, 1)
        }
    }

    fun loadMore() {
        val s = state.value
        if (s.loading || s.loadingMore || !s.hasMore) return
        _state.update { it.copy(loadingMore = true, error = null) }
        job = viewModelScope.launch { request(s.query.trim(), s.typeFilter, s.page + 1) }
    }

    private suspend fun request(query: String, type: String, page: Int) {
        try {
            val next = catalog.search(query, type, page)
            _state.update {
                val merged = if (page == 1) next.items
                    else (it.results + next.items).distinctBy { item -> item.mediaType to item.id }
                it.copy(
                    results = merged,
                    page = page,
                    hasMore = next.hasMore,
                    loading = false,
                    loadingMore = false,
                    error = null,
                    resultToken = if (page == 1) it.resultToken + 1 else it.resultToken,
                )
            }
        } catch (e: CancellationException) { throw e } catch (e: Exception) {
            _state.update { it.copy(loading = false, loadingMore = false, error = e.message ?: "Couldn’t search the catalog.") }
        }
    }
}
