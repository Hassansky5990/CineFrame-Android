package com.cineframe.app.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cineframe.app.data.HistoryEntry
import com.cineframe.app.data.LibraryStore
import com.cineframe.app.data.MediaItem
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class LibraryState(
    val watchlist: List<MediaItem> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val recentSearches: List<String> = emptyList(),
)

class LibraryViewModel(private val library: LibraryStore) : ViewModel() {

    val state: StateFlow<LibraryState> = combine(
        library.watchlist,
        library.history,
        library.recentSearches,
    ) { watchlist, history, recent ->
        LibraryState(watchlist, history, recent)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryState(
            watchlist = library.watchlist.value,
            history = library.history.value,
            recentSearches = library.recentSearches.value,
        ),
    )

    fun removeWatchlist(item: MediaItem) = library.removeFromWatchlist(item.id, item.mediaType)
    fun removeHistory(entry: HistoryEntry) = library.removeHistory(entry.item.id, entry.item.mediaType)
    fun clearSearches() = library.clearSearches()
}
