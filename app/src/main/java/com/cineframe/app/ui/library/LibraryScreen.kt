package com.cineframe.app.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cineframe.app.data.HistoryEntry
import com.cineframe.app.data.MediaItem
import com.cineframe.app.ui.components.ChoiceTab
import com.cineframe.app.ui.components.EmptyState
import com.cineframe.app.ui.components.MediaCard
import com.cineframe.app.ui.components.ProgramHeader
import com.cineframe.app.ui.home.formatTime
import com.cineframe.app.ui.theme.Black
import com.cineframe.app.ui.theme.CardShape
import com.cineframe.app.ui.theme.PlateInk
import com.cineframe.app.ui.theme.Red
import com.cineframe.app.ui.theme.SoftShape
import com.cineframe.app.ui.theme.SurfaceHigh
import com.cineframe.app.ui.theme.TextMuted
import com.cineframe.app.ui.theme.TextPrimary

@Composable
fun LibraryScreen(
    state: LibraryState,
    posterUrl: (String?) -> String?,
    onOpenDetail: (MediaItem) -> Unit,
    onResume: (HistoryEntry) -> Unit,
    onRemoveWatchlist: (MediaItem) -> Unit,
    onRemoveHistory: (HistoryEntry) -> Unit,
    onFindTitles: () -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var sortMode by rememberSaveable { mutableIntStateOf(0) }
    var editing by rememberSaveable { mutableStateOf(false) }
    val sortedWatchlist = remember(state.watchlist, sortMode) { when (sortMode) {
        1 -> state.watchlist.sortedBy { it.title.lowercase() }
        2 -> state.watchlist.sortedByDescending { it.year ?: "" }
        else -> state.watchlist
    } }

    Column(
        Modifier
            .fillMaxSize()
            .background(Black)
            .statusBarsPadding(),
    ) {
        ProgramHeader("Your library", "${state.watchlist.size} saved, ${state.history.size} in history") {
            if (tab == 0 && state.watchlist.isNotEmpty()) TextButton(onClick = { editing = !editing }) {
                Text(if (editing) "Done" else "Edit list", color = PlateInk)
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .selectableGroup().padding(top = 8.dp)
        ) {
            ChoiceTab("Watchlist", tab == 0, { tab = 0 })
            ChoiceTab("Continue watching", tab == 1, { tab = 1; editing = false })
        }

        Spacer(Modifier.height(16.dp))

        if (tab == 0) {
            if (state.watchlist.isEmpty()) {
                EmptyState(
                    title = "Your watchlist is empty",
                    message = "Save a film or series with the bookmark on its title page.",
                    action = { TextButton(onClick = onFindTitles) { Text("Find a title") } },
                    icon = {
                        Box(
                            Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(SurfaceHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.BookmarkBorder,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    },
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(100.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            ChoiceTab("Recent", sortMode == 0, { sortMode = 0 })
                            ChoiceTab("A–Z", sortMode == 1, { sortMode = 1 })
                            ChoiceTab("Year", sortMode == 2, { sortMode = 2 })
                        }
                    }
                    items(sortedWatchlist, key = { "${it.mediaType}-${it.id}" }) { item ->
                        Box {
                            MediaCard(item = item, posterUrl = posterUrl(item.posterPath), onClick = { onOpenDetail(item) })
                            if (editing) SmallRemove(
                                modifier = Modifier.align(Alignment.TopEnd),
                                onClick = { onRemoveWatchlist(item) },
                                contentDescription = "Remove ${item.title} from watchlist",
                            )
                        }
                    }
                }
            }
        } else {
            if (state.history.isEmpty()) {
                EmptyState(
                    title = "Nothing watched yet",
                    action = { TextButton(onClick = onFindTitles) { Text("Browse titles") } },
                    message = "Titles you play show up here with your progress, so you can jump back in.",
                    icon = {
                        Box(
                            Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(SurfaceHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.History,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    },
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.history, key = { "${it.item.mediaType}-${it.item.id}" }) { entry ->
                        HistoryRow(
                            entry = entry,
                            posterUrl = posterUrl(entry.item.posterPath),
                            onResume = { onResume(entry) },
                            onRemove = { onRemoveHistory(entry) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallRemove(modifier: Modifier = Modifier, onClick: () -> Unit, contentDescription: String) {
    Box(
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.7f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Close, contentDescription = contentDescription, tint = Color.White, modifier = Modifier.size(15.dp))
    }
}

@Composable
private fun HistoryRow(
    entry: HistoryEntry,
    posterUrl: String?,
    onResume: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(CardShape)
            .background(SurfaceHigh)
            .clickable(onClick = onResume)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(74.dp)
                .aspectRatio(2f / 3f)
                .clip(SoftShape)
                .background(Black)
        ) {
            AsyncImage(
                model = posterUrl,
                contentDescription = entry.item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (entry.progressFraction > 0) {
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.2f))) {
                    Box(Modifier.fillMaxWidth(entry.progressFraction).height(3.dp).background(Red))
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                entry.item.title,
                color = TextPrimary,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                buildString {
                    if (entry.item.isTv && entry.episode > 0) append("S${entry.season} E${entry.episode}  /  ")
                    if (!entry.episodeTitle.isNullOrBlank()) append("${entry.episodeTitle}  ·  ")
                    if (entry.progressSeconds > 0) append("${formatTime(entry.progressSeconds)} in") else append("Ready to play")
                },
                color = TextMuted,
                style = MaterialTheme.typography.labelMedium,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(Color.White)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Black, modifier = Modifier.size(16.dp))
                Text("Resume", color = Black, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }
        IconButton(onClick = onRemove) {
            Icon(Icons.Rounded.Close, contentDescription = "Remove from history", tint = TextMuted, modifier = Modifier.size(18.dp))
        }
    }
}
