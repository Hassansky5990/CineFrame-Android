package com.cineframe.app.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cineframe.app.data.HistoryEntry
import com.cineframe.app.data.MediaItem
import com.cineframe.app.ui.components.*
import com.cineframe.app.ui.home.formatTime
import com.cineframe.app.ui.theme.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest

private val sorts = listOf("Recently saved", "Title A–Z", "Release year")

@Composable
fun LibraryScreen(state: LibraryState, posterUrl: (String?) -> String?, onOpenDetail: (MediaItem) -> Unit,
    onResume: (HistoryEntry) -> Unit, onRemoveWatchlist: (MediaItem) -> Unit, onRemoveHistory: (HistoryEntry) -> Unit,
    onFindTitles: () -> Unit, tabRetaps: Flow<Unit>) {
    var resumeTab by rememberSaveable { mutableStateOf(false) }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val watchlistScroll = rememberLazyGridState()
    val historyScroll = rememberLazyListState()
    LaunchedEffect(tabRetaps, resumeTab) {
        tabRetaps.collectLatest {
            if (resumeTab) historyScroll.animateScrollToItem(0) else watchlistScroll.animateScrollToItem(0)
        }
    }
    val sorted = remember(state.watchlist, sort) { when (sort) {
        1 -> state.watchlist.sortedBy { it.title.lowercase() }
        2 -> state.watchlist.sortedByDescending { it.year.orEmpty() }
        else -> state.watchlist
    } }
    Column(Modifier.fillMaxSize().background(Paper).statusBarsPadding()) {
        ProgramHeader("Library", "${state.watchlist.size} saved, ${state.history.size} in history") {
            val covers = state.watchlist.take(3)
            if (covers.isNotEmpty()) Box(Modifier.size(84.dp, 60.dp), contentAlignment = Alignment.Center) {
                covers.reversed().forEachIndexed { i, item ->
                    val step = i - (covers.size - 1) / 2f
                    FilmArt(posterUrl(item.posterPath), Modifier.offset(x = (step * 14).dp).rotate(step * 9).size(32.dp, 48.dp).clip(SmallShape))
                }
            }
        }
        LazyRow(Modifier.selectableGroup(), contentPadding = PaddingValues(horizontal = 16.dp)) {
            item { ChoiceTab("Watchlist", !resumeTab, { resumeTab = false }) }
            item { ChoiceTab("Continue watching", resumeTab, { resumeTab = true; editing = false }) }
        }
        if (!resumeTab && sorted.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    TextButton(onClick = { menu = true }) {
                        Text(sorts[sort]); Icon(Icons.Rounded.ExpandMore, "Change sort order", Modifier.size(18.dp))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        sorts.forEachIndexed { index, label -> DropdownMenuItem(text = { Text(label) },
                            trailingIcon = { if (index == sort) Icon(Icons.Rounded.Check, "Selected") },
                            onClick = { sort = index; menu = false }) }
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { editing = !editing }) { Text(if (editing) "Done" else "Edit list") }
            }
        }
        if (!resumeTab) {
            LazyVerticalGrid(state = watchlistScroll, columns = GridCells.Adaptive(132.dp),
                contentPadding = if (sorted.isEmpty()) PaddingValues(0.dp) else PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                if (sorted.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { EmptyLibrary(false, onFindTitles) }
                items(sorted, key = { "${it.mediaType}-${it.id}" }, contentType = { it.mediaType }) { item -> Box {
                    MediaCard(item, posterUrl(item.posterPath)) { onOpenDetail(item) }
                    if (editing) IconButton(onClick = { onRemoveWatchlist(item) }, modifier = Modifier.align(Alignment.TopEnd)) {
                        Icon(Icons.Rounded.Close, "Remove ${item.title} from watchlist", Modifier.size(30.dp).background(Velvet, CircleShape).padding(5.dp), tint = Enamel)
                    }
                } }
            }
        } else {
            LazyColumn(state = historyScroll, contentPadding = if (state.history.isEmpty()) PaddingValues(0.dp) else PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
                if (state.history.isEmpty()) item { EmptyLibrary(true, onFindTitles) }
                items(state.history, key = { "${it.item.mediaType}-${it.item.id}" }, contentType = { "history" }) { entry ->
                    HistoryRow(entry, posterUrl(entry.item.posterPath), { onResume(entry) }, { onRemoveHistory(entry) })
                }
            }
        }
    }
}

@Composable
private fun EmptyLibrary(history: Boolean, onFindTitles: () -> Unit) {
    EmptyState(if (history) "Nothing watched yet" else "Your watchlist is empty",
        if (history) "When you start a film or episode, you can return to it here." else "Choose Save on a title you’d like to come back to.",
        icon = { Icon(if (history) Icons.Rounded.History else Icons.Rounded.BookmarkBorder, null, Modifier.size(38.dp), tint = Plum) },
        action = { Button(onClick = onFindTitles, modifier = Modifier.padding(top = 10.dp)) { Text("Find a title") } })
}

@Composable
private fun HistoryRow(entry: HistoryEntry, poster: String?, onResume: () -> Unit, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Resume ${entry.item.title}", onClick = onResume).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(contentAlignment = Alignment.BottomEnd) {
            FilmArt(poster, Modifier.size(55.dp, 80.dp).clip(SmallShape))
            Icon(Icons.Rounded.PlayArrow, null, Modifier.padding(3.dp).size(24.dp).background(Velvet, CircleShape).padding(3.dp), tint = Enamel)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(entry.item.title, color = Ink, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (entry.item.isTv) Text(listOfNotNull("S${entry.season} E${entry.episode}", entry.episodeTitle).joinToString(" · "),
                color = MutedInk, style = MaterialTheme.typography.labelMedium)
            Text(if (entry.progressSeconds > 0) "Resume at ${formatTime(entry.progressSeconds)}" else "Ready to play",
                color = Plum, style = MaterialTheme.typography.labelMedium)
            if (entry.progressFraction > 0f) LinearProgressIndicator(progress = { entry.progressFraction }, modifier = Modifier.fillMaxWidth().height(3.dp), color = Plum, trackColor = Blush)
        }
        IconButton(onClick = onRemove) { Icon(Icons.Rounded.Close, "Remove ${entry.item.title} from history", tint = MutedInk) }
    }
    HorizontalDivider(color = Hairline)
}
