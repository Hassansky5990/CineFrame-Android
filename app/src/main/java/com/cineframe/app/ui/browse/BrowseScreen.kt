package com.cineframe.app.ui.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cineframe.app.data.MediaItem
import com.cineframe.app.ui.components.ChoiceTab
import com.cineframe.app.ui.components.EmptyState
import com.cineframe.app.ui.components.ErrorState
import com.cineframe.app.ui.components.MediaCard
import com.cineframe.app.ui.components.PosterGridPlaceholder
import com.cineframe.app.ui.components.ProgramHeader
import com.cineframe.app.ui.components.CatalogLine
import com.cineframe.app.ui.components.CollectionEmblem
import com.cineframe.app.ui.components.CollectionPrint
import com.cineframe.app.ui.theme.*
import androidx.compose.ui.draw.clip

@Composable
fun BrowseScreen(
    state: BrowseState,
    mode: String,
    posterUrl: (String?) -> String?,
    onBack: () -> Unit,
    onOpenDetail: (MediaItem) -> Unit,
    onSelectGenre: (Int?) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
) {
    val gridState = rememberLazyGridState()
    var readingList by rememberSaveable(mode) { mutableStateOf(false) }
    val print = CollectionPrint.fromRoute(mode)
    val nearEnd by remember {
        derivedStateOf {
            val info = gridState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && last >= info.totalItemsCount - 4
        }
    }
    LaunchedEffect(nearEnd, state.items.size) {
        if (nearEnd) onLoadMore()
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(CanvasColor)
            .statusBarsPadding(),
    ) {
        ProgramHeader(state.title, onBack = onBack) {
            CollectionEmblem(print, Modifier.size(72.dp, 50.dp).clip(SoftShape).background(print.stock))
        }

        Row(Modifier.fillMaxWidth().padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (state.genres.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.weight(1f).selectableGroup(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item { ChoiceTab("All", state.selectedGenreId == null, { onSelectGenre(null) }) }
                    items(state.genres) { genre ->
                        ChoiceTab(genre.name, state.selectedGenreId == genre.id, { onSelectGenre(genre.id) })
                    }
                }
            } else Spacer(Modifier.weight(1f))
            IconToggleButton(checked = readingList, onCheckedChange = { readingList = it }) {
                Icon(if (readingList) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                    if (readingList) "Show poster grid" else "Show title list", tint = Accent)
            }
        }

        when {
            state.loading -> PosterGridPlaceholder(rows = 2, columns = 2)

            state.error != null && state.items.isEmpty() -> ErrorState(state.error, onRetry)

            state.items.isEmpty() -> EmptyState(
                title = "Nothing here yet",
                message = "No titles matched this list. Try another category.",
            )

            else -> LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(132.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(if (readingList) 0.dp else 18.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(state.items, key = { "${it.mediaType}-${it.id}" }, span = { GridItemSpan(if (readingList) maxLineSpan else 1) }) { item ->
                    if (readingList) CatalogLine(item, posterUrl(item.posterPath)) { onOpenDetail(item) }
                    else MediaCard(item = item, posterUrl = posterUrl(item.posterPath), onClick = { onOpenDetail(item) })
                }
                if (state.loadingMore) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            contentAlignment = Alignment.Center,
                        ) { CircularProgressIndicator(strokeWidth = 2.dp, color = Accent) }
                    }
                }
                state.error?.let { message -> item(span = { GridItemSpan(maxLineSpan) }) {
                    ErrorState(message, onRetry)
                } }
            }
        }
    }
}
