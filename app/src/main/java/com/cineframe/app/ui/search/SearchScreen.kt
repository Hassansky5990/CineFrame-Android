package com.cineframe.app.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.cineframe.app.data.MediaItem
import com.cineframe.app.ui.components.*
import com.cineframe.app.ui.theme.*
import kotlinx.coroutines.flow.Flow

@Composable
fun SearchScreen(state: SearchState, posterUrl: (String?) -> String?, onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit, onTypeFilter: (String) -> Unit, onUseRecent: (String) -> Unit, onClearRecent: () -> Unit,
    onLoadMore: () -> Unit, onOpenResult: (MediaItem, String) -> Unit, onBrowse: (String) -> Unit,
    tabRetaps: Flow<Unit>) {
    val focus = LocalFocusManager.current
    val fieldFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(tabRetaps, fieldFocus, keyboard) {
        tabRetaps.collect {
            fieldFocus.requestFocus()
            keyboard?.show()
        }
    }
    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Column(Modifier.fillMaxSize().background(CanvasColor).statusBarsPadding().imePadding()) {
        if (!keyboardOpen) ProgramHeader("Search") else Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 10.dp)) {
            OutlinedTextField(value = state.query, onValueChange = onQueryChange, singleLine = true, modifier = Modifier.fillMaxWidth().focusRequester(fieldFocus),
                placeholder = { Text("Film or series title", color = MutedInk) },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Plum) },
                trailingIcon = { if (state.query.isNotEmpty()) IconButton(onClick = { onQueryChange("") }) { Icon(Icons.Rounded.Close, "Clear search", tint = Plum) } },
                shape = PillShape, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); onSubmit() }),
                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Enamel, unfocusedContainerColor = SurfaceHigh,
                    focusedTextColor = Ink, unfocusedTextColor = Ink, cursorColor = Plum,
                    focusedBorderColor = Plum, unfocusedBorderColor = Hairline))
        }
        if (state.query.isBlank()) {
            LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
                val useRecent: (String) -> Unit = { focus.clearFocus(); onUseRecent(it) }
                if (keyboardOpen) recentQueries(state.recent, onClearRecent, useRecent)
                item { Text("Browse the catalog", Modifier.padding(top = 16.dp, bottom = 12.dp), style = MaterialTheme.typography.titleLarge, color = Ink) }
                item {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val fontScale = LocalDensity.current.fontScale
                        val columns = when { maxWidth >= 640.dp && fontScale < 1.4f -> 4; maxWidth < 270.dp || fontScale >= 1.6f -> 1; else -> 2 }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CollectionPrint.entries.chunked(columns).forEach { group ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    group.forEach { print -> CollectionTile(print, Modifier.weight(1f)) { focus.clearFocus(); onBrowse(print.route) } }
                                }
                            }
                        }
                    }
                }
                if (!keyboardOpen) recentQueries(state.recent, onClearRecent, useRecent)
            }
        } else {
            LazyRow(Modifier.selectableGroup(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                items(listOf("all" to "All", "movie" to "Films", "tv" to "Series")) { (type, name) ->
                    ChoiceTab(name, type == state.typeFilter, { onTypeFilter(type) })
                }
            }
            val list = rememberLazyListState()
            val nearEnd by remember(list) { derivedStateOf {
                val info = list.layoutInfo
                info.totalItemsCount > 0 && (info.visibleItemsInfo.lastOrNull()?.index ?: -1) >= info.totalItemsCount - 3
            } }
            LaunchedEffect(nearEnd, state.page) {
                if (nearEnd && state.results.isNotEmpty() && state.hasMore && state.error == null) onLoadMore()
            }
            var seenToken by rememberSaveable { mutableStateOf(state.resultToken) }
            LaunchedEffect(state.resultToken) {
                if (state.resultToken != seenToken) {
                    seenToken = state.resultToken
                    list.scrollToItem(0)
                }
            }
            LazyColumn(state = list, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp)) {
                if (state.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = Accent, trackColor = SurfaceHigh) }
                items(state.results, key = { "${it.mediaType}-${it.id}" }, contentType = { it.mediaType }) { item ->
                    CatalogLine(item, posterUrl(item.posterPath)) { focus.clearFocus(); onOpenResult(item, state.query) }
                }
                if (state.error != null) item { ErrorState(state.error, if (state.page > 0) onLoadMore else onSubmit) }
                else if (!state.loading && state.results.isEmpty()) item {
                    if (state.page > 0) EmptyState("No more matches", "Try a different title or change the filter.")
                    else EmptyState("No matches found", "Check the spelling, or try a different title or filter.")
                    if (state.hasMore && !state.loadingMore) TextButton(onClick = onLoadMore) { Text("Search next page") }
                }
                if (state.loadingMore) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = Accent, trackColor = SurfaceHigh) }
            }
        }
    }
}

private fun LazyListScope.recentQueries(queries: List<String>, clear: () -> Unit, open: (String) -> Unit) {
    if (queries.isEmpty()) return
    item(key = "recent-heading") {
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Recent searches", Modifier.weight(1f), color = Ink, style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = clear) { Text("Clear") }
        }
    }
    items(queries, key = { "q:$it" }) { query ->
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { open(query) }.heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.History, null, tint = MutedInk)
            Text(query, Modifier.padding(start = 12.dp), color = Ink)
        }
    }
}
