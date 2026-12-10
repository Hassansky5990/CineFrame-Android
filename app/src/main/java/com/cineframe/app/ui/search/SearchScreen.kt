package com.cineframe.app.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.cineframe.app.data.MediaItem
import com.cineframe.app.ui.components.EmptyState
import com.cineframe.app.ui.components.ErrorState
import com.cineframe.app.ui.components.MediaCard
import com.cineframe.app.ui.components.PosterGridPlaceholder
import com.cineframe.app.ui.theme.Black
import com.cineframe.app.ui.theme.SurfaceHigh
import com.cineframe.app.ui.theme.TextMuted
import com.cineframe.app.ui.theme.TextPrimary

@Composable
fun SearchScreen(
    state: SearchState,
    posterUrl: (String?) -> String?,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onTypeFilter: (String) -> Unit,
    onUseRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenDetail: (MediaItem) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val gridState = rememberLazyGridState()
    val nearEnd by remember {
        derivedStateOf {
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = gridState.layoutInfo.totalItemsCount
            total > 0 && last >= total - 4
        }
    }
    LaunchedEffect(nearEnd, state.results.size) {
        if (nearEnd) onLoadMore()
    }

    val displayed = when (state.typeFilter) {
        "movie" -> state.results.filter { !it.isTv }
        "tv" -> state.results.filter { it.isTv }
        else -> state.results
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Black)
            .statusBarsPadding()
            .imePadding(),
    ) {
        Text(
            "Search",
            style = MaterialTheme.typography.headlineLarge,
            color = TextPrimary,
            modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 10.dp),
        )
        TextField(
            value = state.query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(18.dp)),
            placeholder = { Text("Movies, series, anime…", color = TextMuted) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextMuted) },
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = TextMuted)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                focusManager.clearFocus()
                onSubmit()
            }),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = SurfaceHigh,
                unfocusedContainerColor = SurfaceHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = Color.White,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
            ),
        )

        if (state.results.isNotEmpty()) {
            Row(
                Modifier.padding(start = 16.dp, top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip("All", state.typeFilter == "all") { onTypeFilter("all") }
                FilterChip("Movies", state.typeFilter == "movie") { onTypeFilter("movie") }
                FilterChip("Series", state.typeFilter == "tv") { onTypeFilter("tv") }
            }
        }

        when {
            state.loading -> {
                Spacer(Modifier.height(18.dp))
                PosterGridPlaceholder(rows = 3)
            }

            state.error != null -> ErrorState(state.error, onRetry = onSubmit)

            state.results.isNotEmpty() && displayed.isEmpty() -> EmptyState(
                title = "Nothing of this type",
                message = "No ${if (state.typeFilter == "tv") "series" else "movies"} in these results. Try “All”.",
            )

            state.results.isEmpty() && state.submitted -> EmptyState(
                title = "No matches",
                message = "Nothing came back for \"${state.query}\". Try a shorter title or check the spelling.",
            )

            state.results.isEmpty() -> {
                if (state.recent.isNotEmpty()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 8.dp, top = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Recent",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onClearRecent) { Text("Clear", color = TextMuted) }
                    }
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        state.recent.forEach { query ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SurfaceHigh)
                                    .clickable { onUseRecent(query) }
                                    .padding(horizontal = 14.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = TextMuted,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.size(10.dp))
                                Text(
                                    query,
                                    color = TextPrimary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = 1.dp),
                                )
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White.copy(alpha = 0.06f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text("Search", color = TextMuted, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                } else {
                    EmptyState(
                        title = "Find something to watch",
                        message = "Search across movies, series and anime. Results appear as you type.",
                    )
                }
            }

            else -> {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(displayed, key = { "${it.mediaType}-${it.id}" }) { item ->
                        MediaCard(item = item, posterUrl = posterUrl(item.posterPath), onClick = { onOpenDetail(item) })
                    }
                    if (state.loadingMore) {
                        item {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                contentAlignment = Alignment.Center,
                            ) { CircularProgressIndicator(strokeWidth = 2.dp, color = Color.White) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(if (selected) Color.White else SurfaceHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            label,
            color = if (selected) Black else TextMuted,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}
