package com.cineframe.app.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cineframe.app.data.MediaItem
import com.cineframe.app.ui.components.*
import com.cineframe.app.ui.theme.*

@Composable
fun SearchScreen(state: SearchState, posterUrl: (String?) -> String?, onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit, onTypeFilter: (String) -> Unit, onUseRecent: (String) -> Unit, onClearRecent: () -> Unit,
    onLoadMore: () -> Unit, onOpenDetail: (MediaItem) -> Unit, onBrowse: (String) -> Unit) {
    val focus = LocalFocusManager.current
    Column(Modifier.fillMaxSize().background(Black).statusBarsPadding().imePadding()) {
        ProgramHeader("Search")
        Box(Modifier.fillMaxWidth().background(Plate).padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
            TextField(value = state.query, onValueChange = onQueryChange, singleLine = true, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Film or series title", color = PlateCaption) },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = PlateInk) },
                trailingIcon = { if (state.query.isNotEmpty()) IconButton(onClick = { onQueryChange("") }) { Icon(Icons.Rounded.Close, "Clear search", tint = PlateInk) } },
                shape = SmallShape, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); onSubmit() }),
                colors = TextFieldDefaults.colors(focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                    focusedTextColor = PlateInk, unfocusedTextColor = PlateInk, cursorColor = PlateInk,
                    focusedIndicatorColor = PlateInk, unfocusedIndicatorColor = Color.Transparent))
        }
        if (state.query.isBlank()) {
            LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
                if (state.recent.isNotEmpty()) {
                    item { Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Recent searches", Modifier.weight(1f), color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = onClearRecent) { Text("Clear") }
                    } }
                    items(state.recent, key = { "q:$it" }) { query ->
                        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { focus.clearFocus(); onUseRecent(query) }.heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.History, null, tint = TextMuted); Text(query, Modifier.padding(start = 12.dp), color = TextPrimary)
                        }
                    }
                }
                item { Text("Browse the catalog", Modifier.padding(top = 20.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium, color = TextMuted) }
                items(listOf("movie" to "Films", "tv" to "Series", "anime" to "Anime", "trending" to "Trending this week")) { (route, label) ->
                    Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { focus.clearFocus(); onBrowse(route) }.heightIn(min = 64.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.displayMedium, color = TextPrimary)
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = Iris)
                    }
                    HorizontalDivider(color = Hairline)
                }
            }
        } else {
            Row(Modifier.selectableGroup().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("all" to "All", "movie" to "Films", "tv" to "Series").forEach { (type, name) ->
                    ChoiceTab(name, type == state.typeFilter, { onTypeFilter(type) })
                }
            }
            key(state.query, state.typeFilter) {
                val list = rememberLazyListState()
                val nearEnd by remember { derivedStateOf {
                    val info = list.layoutInfo
                    info.totalItemsCount > 0 && (info.visibleItemsInfo.lastOrNull()?.index ?: -1) >= info.totalItemsCount - 3
                } }
                LaunchedEffect(nearEnd, state.page) {
                    if (nearEnd && state.results.isNotEmpty() && state.hasMore && state.error == null) onLoadMore()
                }
                LazyColumn(state = list, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp)) {
                    if (state.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = Iris, trackColor = SurfaceHigh) }
                    items(state.results, key = { "${it.mediaType}-${it.id}" }) { item ->
                        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { focus.clearFocus(); onOpenDetail(item) }
                            .padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(posterUrl(item.posterPath), null, Modifier.size(50.dp, 74.dp).clip(SmallShape).background(SurfaceHigh), contentScale = ContentScale.Crop)
                            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                Text(item.title, color = TextPrimary, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(listOfNotNull(if (item.isTv) "Series" else "Film", item.year).joinToString(", "), color = TextMuted, style = MaterialTheme.typography.bodyMedium)
                            }
                            RatingPill(item.voteAverage)
                        }
                        HorizontalDivider(color = Hairline)
                    }
                    if (state.error != null) item { ErrorState(state.error, if (state.page > 0) onLoadMore else onSubmit) }
                    else if (!state.loading && state.results.isEmpty()) item {
                        EmptyState("No matches on this page", "Try a different title or change the filter.")
                        if (state.hasMore && !state.loadingMore) TextButton(onClick = onLoadMore) { Text("Search next page") }
                    }
                    if (state.loadingMore) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = Iris, trackColor = SurfaceHigh) }
                }
            }
        }
    }
}
