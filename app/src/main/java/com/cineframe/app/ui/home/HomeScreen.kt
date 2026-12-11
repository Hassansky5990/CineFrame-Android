package com.cineframe.app.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cineframe.app.data.HistoryEntry
import com.cineframe.app.data.MediaItem
import com.cineframe.app.ui.components.*
import com.cineframe.app.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(state: HomeState, posterUrl: (String?) -> String?, backdropUrl: (String?) -> String?,
    onOpenDetail: (MediaItem) -> Unit, onSeeAll: (String) -> Unit, onPlay: (MediaItem) -> Unit,
    onResume: (HistoryEntry) -> Unit, onOpenSettings: () -> Unit, onRetry: () -> Unit, onRefresh: suspend () -> Unit) {
    val pull = rememberPullToRefreshState()
    if (pull.isRefreshing) LaunchedEffect(Unit) {
        try { onRefresh() } finally { pull.endRefresh() }
    }
    Box(Modifier.fillMaxSize().background(Black).statusBarsPadding().nestedScroll(pull.nestedScrollConnection)) {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = "masthead") {
                Row(Modifier.fillMaxWidth().background(Plate).padding(start = 20.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    FrameMark(Modifier.size(31.dp), PlateInk)
                    Spacer(Modifier.width(10.dp))
                    Text("CineFrame", Modifier.weight(1f).semantics { heading() }, color = PlateInk,
                        style = MaterialTheme.typography.headlineLarge)
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Rounded.Tune, "Settings", tint = PlateInk) }
                }
            }
            if (state.hero.isNotEmpty()) item(key = "feature") {
                ProgramCover(state.hero, backdropUrl, posterUrl, onOpenDetail, onPlay)
            }
            if (state.continueWatching.isNotEmpty()) item(key = "resume") {
                SectionHeader("Continue watching")
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.continueWatching, key = { "${it.item.mediaType}-${it.item.id}" }) { entry ->
                        ResumeSlip(entry, posterUrl(entry.item.posterPath)) { onResume(entry) }
                    }
                }
            }
            if (state.loading) item(key = "loading") { ShelfPlaceholder() }
            state.error?.let { message -> item(key = "error") { ErrorState(message, onRetry) } }
            if (state.newEpisodes.isNotEmpty()) item(key = "aired") {
                SectionHeader("New episodes this week")
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.newEpisodes, key = { it.item.id }) { ep ->
                        val entry = HistoryEntry(ep.item, ep.season, ep.episode, ep.title)
                        ResumeSlip(entry, posterUrl(ep.item.posterPath)) { onResume(entry) }
                    }
                }
            }
            state.shelves.forEach { shelf ->
                item(key = "heading-${shelf.route}") {
                    SectionHeader(shelf.title, action = { TextButton(onClick = { onSeeAll(shelf.route) }) { Text("View all", color = Iris) } })
                }
                item(key = "shelf-${shelf.route}") {
                    if (shelf.route == "trending") TrendingChart(shelf.items, posterUrl, onOpenDetail)
                    else PosterStrip(shelf.items, posterUrl, onOpenDetail)
                }
            }
            if (state.because.isNotEmpty()) item(key = "similar") {
                SectionHeader("Because you watched ${state.becauseTitle}")
                PosterStrip(state.because, posterUrl, onOpenDetail)
            }
        }
        PullToRefreshContainer(state = pull, modifier = Modifier.align(Alignment.TopCenter))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProgramCover(items: List<MediaItem>, backdropUrl: (String?) -> String?, posterUrl: (String?) -> String?,
    onOpen: (MediaItem) -> Unit, onPlay: (MediaItem) -> Unit) {
    val pager = rememberPagerState { items.size }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().background(Plate)) {
        HorizontalPager(state = pager, key = { "${items[it].mediaType}-${items[it].id}" }) { page ->
            val item = items[page]
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                val art: @Composable (Modifier) -> Unit = { modifier ->
                    Box(modifier.clip(SmallShape).background(SurfaceHigh)
                        .clickable(role = Role.Button, onClickLabel = "Open ${item.title}") { onOpen(item) },
                        contentAlignment = Alignment.Center) {
                        FrameMark(Modifier.size(42.dp), TextMuted)
                        AsyncImage(backdropUrl(item.backdropPath) ?: posterUrl(item.posterPath), item.title,
                            Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                }
                val caption: @Composable (Modifier) -> Unit = { modifier ->
                    Column(modifier) {
                        Text(listOfNotNull(if (item.isTv) "Series" else "Film", item.year).joinToString("  /  "),
                            color = PlateCaption, style = MaterialTheme.typography.labelMedium)
                        Text(item.title, Modifier.semantics { heading() }, color = PlateInk,
                            style = MaterialTheme.typography.displayMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (item.overview.isNotBlank()) Text(item.overview, Modifier.padding(top = 3.dp), color = PlateCaption,
                            style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (maxWidth >= 600.dp) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    art(Modifier.weight(1.2f).aspectRatio(2.35f)); caption(Modifier.weight(1f))
                } else Column {
                    art(Modifier.fillMaxWidth().aspectRatio(2.35f))
                    caption(Modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp))
                }
            }
        }
        val page = pager.currentPage.coerceIn(items.indices)
        val item = items[page]
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { onPlay(item) }, shape = SmallShape,
                colors = ButtonDefaults.buttonColors(containerColor = PlateInk, contentColor = Ticket),
                contentPadding = PaddingValues(horizontal = 14.dp)) {
                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                Text(if (item.isTv) "Episodes" else "Play film", Modifier.padding(start = 3.dp))
            }
            TextButton(onClick = { onOpen(item) }) { Text("Details", color = PlateInk) }
            Spacer(Modifier.weight(1f))
            if (items.size > 1) {
                IconButton(onClick = { scope.launch { pager.animateScrollToPage((page - 1 + items.size) % items.size) } }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous feature", tint = PlateInk)
                }
                Text("${page + 1}/${items.size}", color = PlateCaption, style = MaterialTheme.typography.labelMedium)
                IconButton(onClick = { scope.launch { pager.animateScrollToPage((page + 1) % items.size) } }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next feature", tint = PlateInk)
                }
            }
        }
    }
}

@Composable
private fun PosterStrip(media: List<MediaItem>, posterUrl: (String?) -> String?, onOpen: (MediaItem) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(media, key = { "${it.mediaType}-${it.id}" }) { item ->
            MediaCard(item, posterUrl(item.posterPath), width = 116, onClick = { onOpen(item) })
        }
    }
}

@Composable
private fun TrendingChart(media: List<MediaItem>, posterUrl: (String?) -> String?, onOpen: (MediaItem) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        items((minOf(12, media.size) + 2) / 3) { column ->
            Column(Modifier.width(272.dp)) {
                for (index in column * 3 until minOf(column * 3 + 3, media.size, 12)) {
                    val item = media[index]
                    Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(item) }.padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("${index + 1}", Modifier.width(32.dp), style = MaterialTheme.typography.headlineMedium, color = Iris)
                        AsyncImage(posterUrl(item.posterPath), null, Modifier.size(38.dp, 54.dp).clip(SmallShape).background(SurfaceHigh), contentScale = ContentScale.Crop)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(listOfNotNull(if (item.isTv) "Series" else "Film", item.year).joinToString(", "), color = TextMuted, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (index % 3 != 2) HorizontalDivider(color = Hairline)
                }
            }
        }
    }
}

@Composable
private fun ResumeSlip(entry: HistoryEntry, poster: String?, onPlay: () -> Unit) {
    Row(Modifier.width(270.dp).clip(SoftShape).background(SurfaceHigh).clickable(role = Role.Button, onClick = onPlay).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        AsyncImage(poster, null, Modifier.size(40.dp, 58.dp).clip(SmallShape), contentScale = ContentScale.Crop)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(entry.item.title, color = TextPrimary, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val meta = listOfNotNull(if (entry.item.isTv) "S${entry.season} E${entry.episode}" else "Film",
                entry.episodeTitle?.takeIf { it.isNotBlank() }, if (entry.progressSeconds > 0) formatTime(entry.progressSeconds) else null)
            Text(meta.joinToString("  /  "), color = TextMuted, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (entry.progressFraction > 0f) LinearProgressIndicator(progress = { entry.progressFraction },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(3.dp), color = Iris, trackColor = Hairline)
        }
        Icon(Icons.Rounded.PlayArrow, null, tint = Ticket)
    }
}

fun formatTime(seconds: Int): String = when {
    seconds < 60 -> "${seconds.coerceAtLeast(0)}s"
    seconds < 3600 -> "${seconds / 60}m"
    else -> "${seconds / 3600}h ${seconds % 3600 / 60}m"
}
