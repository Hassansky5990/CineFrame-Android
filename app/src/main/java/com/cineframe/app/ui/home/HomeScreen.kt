package com.cineframe.app.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.cineframe.app.data.HistoryEntry
import com.cineframe.app.data.MediaItem
import com.cineframe.app.ui.components.ErrorState
import com.cineframe.app.ui.components.MediaCard
import com.cineframe.app.ui.components.RatingPill
import com.cineframe.app.ui.components.SectionHeader
import com.cineframe.app.ui.components.ShelfPlaceholder
import com.cineframe.app.ui.components.ShimmerBox
import com.cineframe.app.ui.theme.Black
import com.cineframe.app.ui.theme.Red
import com.cineframe.app.ui.theme.SurfaceHigh
import com.cineframe.app.ui.theme.TextMuted
import com.cineframe.app.ui.theme.TextPrimary
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    state: HomeState,
    posterUrl: (String?) -> String?,
    backdropUrl: (String?) -> String?,
    onOpenDetail: (MediaItem) -> Unit,
    onSeeAll: (String) -> Unit,
    onPlay: (MediaItem) -> Unit,
    onResume: (HistoryEntry) -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Black),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            if (state.hero.isNotEmpty()) {
                HeroCarousel(
                    items = state.hero,
                    backdropUrl = backdropUrl,
                    onOpenDetail = onOpenDetail,
                    onPlay = onPlay,
                    onOpenSettings = onOpenSettings,
                )
            } else {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                ) {
                    ShimmerBox(Modifier.fillMaxSize(), corner = 0)
                    BrandBar(onOpenSettings, Modifier.align(Alignment.TopStart))
                }
            }
        }

        if (state.loading) {
            item { Spacer(Modifier.height(18.dp)) }
            item { ShelfPlaceholder() }
            item { ShelfPlaceholder() }
        } else if (state.error != null && state.shelves.isEmpty()) {
            item { ErrorState(state.error, onRetry) }
        } else {
            if (state.continueWatching.isNotEmpty()) {
                item {
                    SectionHeader("Pick up where you left off", subtitle = "Continue watching")
                }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.continueWatching, key = { "${it.item.mediaType}-${it.item.id}" }) { entry ->
                            ContinueCard(
                                entry = entry,
                                posterUrl = posterUrl(entry.item.posterPath),
                                onClick = { onResume(entry) },
                            )
                        }
                    }
                }
            }

            if (state.newEpisodes.isNotEmpty()) {
                item {
                    SectionHeader("New episodes", subtitle = "Fresh out")
                }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.newEpisodes, key = { "ne-${it.item.id}-${it.season}-${it.episode}" }) { newEp ->
                            val entry = HistoryEntry(
                                item = newEp.item,
                                season = newEp.season,
                                episode = newEp.episode,
                                episodeTitle = newEp.title,
                            )
                            ContinueCard(
                                entry = entry,
                                posterUrl = posterUrl(entry.item.posterPath),
                                onClick = { onResume(entry) },
                            )
                        }
                    }
                }
            }

            state.shelves.forEach { shelf ->
                item {
                    SectionHeader(
                        shelf.title,
                        action = shelf.route?.let { route ->
                            @Composable {
                                TextButton(onClick = { onSeeAll(route) }) {
                                    Text("See all", color = TextMuted)
                                }
                            }
                        },
                    )
                }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(shelf.items, key = { "${it.mediaType}-${it.id}" }) { item ->
                            MediaCard(
                                item = item,
                                posterUrl = posterUrl(item.posterPath),
                                width = 124,
                                onClick = { onOpenDetail(item) },
                            )
                        }
                    }
                }
            }

            if (state.because.isNotEmpty() && state.becauseTitle != null) {
                item { SectionHeader("Because you watched ${state.becauseTitle}", subtitle = "More like this") }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.because, key = { "${it.mediaType}-${it.id}" }) { item ->
                            MediaCard(
                                item = item,
                                posterUrl = posterUrl(item.posterPath),
                                width = 124,
                                onClick = { onOpenDetail(item) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun HeroCarousel(
    items: List<MediaItem>,
    backdropUrl: (String?) -> String?,
    onOpenDetail: (MediaItem) -> Unit,
    onPlay: (MediaItem) -> Unit,
    onOpenSettings: () -> Unit,
) {
    if (items.isEmpty()) return
    val pagerState = androidx.compose.foundation.pager.rememberPagerState(initialPage = 0) { items.size }
    LaunchedEffect(items) {
        if (items.size > 1) {
            while (true) {
                delay(9_000)
                if (!pagerState.isScrollInProgress) {
                    pagerState.animateScrollToPage((pagerState.currentPage + 1) % items.size)
                }
            }
        }
    }

    Box(
        Modifier
            .fillMaxWidth()
            .height(540.dp)
    ) {
        androidx.compose.foundation.pager.HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val current = items[page]
            Box(Modifier.fillMaxSize()) {
                AsyncImage(
                    model = backdropUrl(current.backdropPath),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Black.copy(alpha = 0.15f),
                                0.45f to Black.copy(alpha = 0.2f),
                                0.72f to Black.copy(alpha = 0.86f),
                                1f to Black,
                            )
                        )
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                0f to Black.copy(alpha = 0.72f),
                                0.6f to Color.Transparent,
                            )
                        )
                )
                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 36.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Red)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                "FEATURED",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp,
                                color = Color.White,
                            )
                        }
                        Text(
                            if (current.isTv) "SERIES" else "MOVIE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = TextMuted,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        current.title,
                        style = MaterialTheme.typography.displayMedium,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        current.year?.let {
                            Text(it, color = TextMuted, style = MaterialTheme.typography.labelLarge)
                        }
                        RatingPill(current.voteAverage)
                        Text(
                            if (current.isTv) "Series" else "Movie",
                            color = TextMuted,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    if (current.overview.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            current.overview,
                            color = TextPrimary.copy(alpha = 0.78f),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onPlay(current) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Black),
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 13.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { onOpenDetail(current) },
                            shape = RoundedCornerShape(50),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 13.dp),
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Details", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        BrandBar(onOpenSettings, Modifier.align(Alignment.TopStart))

        Row(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = 20.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            items.indices.forEach { i ->
                val active = i == pagerState.currentPage
                Box(
                    Modifier
                        .height(3.dp)
                        .width(if (active) 18.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (active) Color.White else Color.White.copy(alpha = 0.28f))
                )
            }
        }
    }
}

@Composable
private fun BrandBar(onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 10.dp, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Black,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            "cineframe",
            color = TextPrimary,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
        )
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onOpenSettings) {
            Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = Color.White.copy(alpha = 0.85f))
        }
    }
}

@Composable
private fun ContinueCard(entry: HistoryEntry, posterUrl: String?, onClick: () -> Unit) {
    Column(Modifier.width(116.dp).clickable(onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceHigh)
        ) {
            AsyncImage(
                model = posterUrl,
                contentDescription = entry.item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (entry.progressFraction > 0f) {
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.18f))
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(entry.progressFraction)
                            .height(3.dp)
                            .background(Red)
                    )
                }
            }
            if (entry.episode > 0) {
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.75f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        "S${entry.season} E${entry.episode}",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            entry.item.title,
            color = TextPrimary,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!entry.episodeTitle.isNullOrBlank()) {
            Text(
                entry.episodeTitle,
                color = TextMuted,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            if (entry.progressSeconds > 0) "Resume ${formatTime(entry.progressSeconds)}" else if (entry.episode > 0) "Continue S${entry.season} E${entry.episode}" else "Continue",
            color = TextMuted,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

fun formatTime(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}
