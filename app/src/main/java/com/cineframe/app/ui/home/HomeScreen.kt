package com.cineframe.app.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cineframe.app.data.HistoryEntry
import com.cineframe.app.data.MediaItem
import com.cineframe.app.ui.components.*
import com.cineframe.app.ui.theme.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeState, posterUrl: (String?) -> String?, backdropUrl: (String?) -> String?,
    onOpenDetail: (MediaItem) -> Unit, onSeeAll: (String) -> Unit, onPlay: (MediaItem) -> Unit,
    onResume: (HistoryEntry) -> Unit, onOpenSettings: () -> Unit, onRetry: () -> Unit, onRefresh: suspend () -> Unit,
    tabRetaps: Flow<Unit>,
) {
    val pull = rememberPullToRefreshState()
    val feed = rememberLazyListState()
    LaunchedEffect(tabRetaps, feed) { tabRetaps.collectLatest { feed.animateScrollToItem(0) } }
    if (pull.isRefreshing) LaunchedEffect(Unit) { try { onRefresh() } finally { pull.endRefresh() } }
    Box(Modifier.fillMaxSize().background(CanvasColor).statusBarsPadding().nestedScroll(pull.nestedScrollConnection)) {
        LazyColumn(state = feed, contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = "masthead") {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    FrameMark(Modifier.size(36.dp), Plum)
                    Text("CineFrame", Modifier.weight(1f).padding(start = 8.dp).semantics { heading() },
                        color = Ink, style = MaterialTheme.typography.headlineLarge)
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Rounded.Tune, "Settings", tint = Plum) }
                }
            }
            if (state.hero.isNotEmpty()) item(key = "feature") {
                FeatureTickets(state.hero, posterUrl, backdropUrl, onOpenDetail, onPlay)
            }
            if (state.loading) item(key = "loading") { ShelfPlaceholder() }
            if (state.continueWatching.isNotEmpty()) item(key = "resume") {
                SectionHeader("Continue watching")
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.continueWatching, key = { "${it.item.mediaType}-${it.item.id}" }) { entry ->
                        ResumeSlip(entry, backdropUrl(entry.item.backdropPath) ?: posterUrl(entry.item.posterPath)) { onResume(entry) }
                    }
                }
            }
            state.error?.let { message -> item(key = "error") { ErrorState(message, onRetry) } }
            if (state.newEpisodes.isNotEmpty()) item(key = "aired") {
                SectionHeader("New episodes this week")
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.newEpisodes, key = { it.item.id }) { ep ->
                        val entry = HistoryEntry(ep.item, ep.season, ep.episode, ep.title)
                        ResumeSlip(entry, backdropUrl(ep.item.backdropPath) ?: posterUrl(ep.item.posterPath)) { onResume(entry) }
                    }
                }
            }
            state.shelves.forEach { shelf ->
                item(key = "heading-${shelf.route}") {
                    // For you comes from taste queries, not a browse route, so it has no View all.
                    val seeAll: (@Composable () -> Unit)? = if (shelf.route != "foryou") {
                        {
                            TextButton(onClick = { onSeeAll(shelf.route) }) {
                                Text("View all")
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(17.dp))
                            }
                        }
                    } else null
                    SectionHeader(shelf.title, action = seeAll)
                }
                item(key = "shelf-${shelf.route}") {
                    if (shelf.route == "trending") TrendingStrip(shelf.items, backdropUrl, posterUrl, onOpenDetail)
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
private fun FeatureTickets(media: List<MediaItem>, posterUrl: (String?) -> String?, backdropUrl: (String?) -> String?,
    onOpen: (MediaItem) -> Unit, onPlay: (MediaItem) -> Unit) {
    val pager = rememberPagerState { media.size }
    val scope = rememberCoroutineScope()
    // Rotate the featured ticket every 10 s. A manual swipe cancels the
    // pending delay, so the next move is always a full 10 s after the reader
    // settles. The animation launches outside the flow collector; otherwise
    // its own scroll state would cancel it mid-flight.
    LaunchedEffect(pager, media.size) {
        if (media.size <= 1) return@LaunchedEffect
        snapshotFlow { pager.isScrollInProgress }.collectLatest { scrolling ->
            if (scrolling) return@collectLatest
            delay(10_000)
            scope.launch { pager.animateScrollToPage((pager.currentPage + 1) % media.size) }
        }
    }
    Column {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Featured", Modifier.weight(1f).semantics { heading() }, color = TextPrimary, style = MaterialTheme.typography.titleLarge)
            if (media.size > 1) FeatureNav(pager, media.size, scope)
        }
        HorizontalPager(state = pager, key = { "${media[it].mediaType}-${media[it].id}" },
            contentPadding = PaddingValues(horizontal = 16.dp), pageSpacing = 10.dp) { index ->
            val item = media[index]
            FeatureTicket(item, posterUrl(item.posterPath), backdropUrl(item.backdropPath), { onOpen(item) }, { onPlay(item) })
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FeatureNav(pager: PagerState, count: Int, scope: CoroutineScope) {
    // Reading the page here keeps the pager and its tickets out of the
    // recomposition that a page change would otherwise trigger.
    val page = pager.currentPage
    IconButton(onClick = { scope.launch { pager.animateScrollToPage((page + count - 1) % count) } }) {
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous feature", tint = Plum)
    }
    Text("${page + 1} of $count", color = TextMuted, style = MaterialTheme.typography.labelMedium)
    IconButton(onClick = { scope.launch { pager.animateScrollToPage((page + 1) % count) } }) {
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next feature", tint = Plum)
    }
}

@Composable
internal fun FeatureTicket(item: MediaItem, poster: String?, still: String?, onOpen: () -> Unit, onPlay: () -> Unit) {
    val density = LocalDensity.current
    var footer by remember { mutableIntStateOf(0) }
    val seam = if (footer > 0) footer.toFloat() else with(density) { 60.dp.toPx() }
    val shape = remember(seam) { AdmissionShape(seam) }
    Column(Modifier.fillMaxWidth().clip(shape).background(Velvet)) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(16.dp)) {
            val stacked = maxWidth < 250.dp || (density.fontScale >= 1.4f && maxWidth < 440.dp)
            val wide = maxWidth >= 540.dp && still != null
            val artWidth = (maxWidth * if (wide) .48f else .38f).coerceAtMost(if (wide) 350.dp else 170.dp)
            val caption: @Composable (Modifier) -> Unit = { modifier ->
                Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(listOfNotNull(if (item.isTv) "Series" else "Film", item.year).joinToString(", "),
                        color = Petal, style = MaterialTheme.typography.labelMedium)
                    Text(item.title, Modifier.semantics { heading() }, color = Enamel, style = MaterialTheme.typography.displayMedium,
                        maxLines = 3, overflow = TextOverflow.Ellipsis)
                    if (item.overview.isNotBlank()) Text(item.overview, color = Enamel.copy(alpha = .87f),
                        style = MaterialTheme.typography.bodyMedium, maxLines = if (stacked) 2 else 3, overflow = TextOverflow.Ellipsis)
                    RatingPill(item.voteAverage, color = Petal)
                }
            }
            if (stacked) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FilmArt(still ?: poster, Modifier.fillMaxWidth().aspectRatio(2.5f).clip(SmallShape))
                caption(Modifier.fillMaxWidth())
            } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                FilmArt(if (wide) still else poster ?: still,
                    Modifier.width(artWidth).aspectRatio(if (wide) 1.6f else 2f / 3f).clip(SmallShape))
                caption(Modifier.weight(1f))
            }
        }
        Canvas(Modifier.fillMaxWidth().height(1.dp).padding(horizontal = 10.dp)) {
            drawLine(Petal.copy(alpha = .48f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2),
                strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())))
        }
        Row(Modifier.fillMaxWidth().onSizeChanged { footer = it.height }.padding(horizontal = 16.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Button(onClick = onPlay, shape = CircleShape, colors = ButtonDefaults.buttonColors(containerColor = Petal, contentColor = Velvet)) {
                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                Text(if (item.isTv) "Episodes" else "Play film", Modifier.padding(start = 5.dp))
            }
            TextButton(onClick = onOpen) { Text("Details", color = Enamel) }
        }
    }
}

@Composable
private fun PosterStrip(media: List<MediaItem>, posterUrl: (String?) -> String?, onOpen: (MediaItem) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(media, key = { "${it.mediaType}-${it.id}" }, contentType = { it.mediaType }) { item ->
            MediaCard(item, posterUrl(item.posterPath), width = 128, onClick = { onOpen(item) })
        }
    }
}

@Composable
private fun TrendingStrip(media: List<MediaItem>, stillUrl: (String?) -> String?, posterUrl: (String?) -> String?, onOpen: (MediaItem) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        itemsIndexed(media.take(12), key = { _, m -> "${m.mediaType}-${m.id}" }, contentType = { _, m -> m.mediaType }) { index, m ->
            Column(Modifier.width(208.dp).clickable(role = Role.Button) { onOpen(m) }) {
                FilmArt(stillUrl(m.backdropPath) ?: posterUrl(m.posterPath), Modifier.fillMaxWidth().aspectRatio(1.88f).clip(SoftShape))
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    Text("${index + 1}", color = Plum, style = MaterialTheme.typography.displayMedium)
                    Column {
                        Text(m.title, color = Ink, style = MaterialTheme.typography.titleMedium, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(listOfNotNull(if (m.isTv) "Series" else "Film", m.year).joinToString(", "), color = MutedInk, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ResumeSlip(entry: HistoryEntry, artwork: String?, onPlay: () -> Unit) {
    val meta = listOfNotNull(
        if (entry.item.isTv) "S${entry.season} E${entry.episode}" else entry.item.year ?: "Film",
        entry.episodeTitle?.takeIf(String::isNotBlank),
    ).joinToString(" · ")
    val remaining = entry.durationSeconds - entry.progressSeconds
    val timeLabel = when {
        entry.durationSeconds > entry.progressSeconds && entry.progressSeconds > 0 -> "${formatTime(remaining)} left"
        entry.progressSeconds > 0 -> "${formatTime(entry.progressSeconds)} watched"
        entry.item.isTv -> "New episode"
        else -> "Ready to play"
    }
    Row(Modifier.width(300.dp).clip(SoftShape).background(Panel).border(1.dp, Hairline, SoftShape)
            .clickable(role = Role.Button, onClickLabel = "Resume ${entry.item.title}", onClick = onPlay).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(contentAlignment = Alignment.Center) {
            FilmArt(artwork, Modifier.size(94.dp, 60.dp).clip(SmallShape))
            Icon(Icons.Rounded.PlayArrow, null, Modifier.size(30.dp).background(Velvet.copy(alpha = .87f), CircleShape).padding(4.dp), tint = Enamel)
        }
        Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(entry.item.title, color = Ink, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(meta, color = MutedInk, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (entry.progressFraction > 0f) {
                    LinearProgressIndicator(progress = { entry.progressFraction },
                        modifier = Modifier.weight(1f).height(3.dp).clip(PillShape), color = Plum, trackColor = Blush)
                    Spacer(Modifier.width(8.dp))
                }
                Text(timeLabel, color = Plum, style = MaterialTheme.typography.labelSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

fun formatTime(seconds: Int): String = when {
    seconds < 60 -> "${seconds.coerceAtLeast(0)}s"
    seconds < 3600 -> "${seconds / 60}m"
    else -> "${seconds / 3600}h ${seconds % 3600 / 60}m"
}
