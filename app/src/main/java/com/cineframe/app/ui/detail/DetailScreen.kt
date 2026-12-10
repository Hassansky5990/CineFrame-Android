package com.cineframe.app.ui.detail

import android.content.Intent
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import com.cineframe.app.data.Episode
import com.cineframe.app.data.MediaDetail
import com.cineframe.app.data.MediaItem
import com.cineframe.app.ui.components.ErrorState
import com.cineframe.app.ui.components.MediaCard
import com.cineframe.app.ui.components.RatingPill
import com.cineframe.app.ui.components.SectionHeader
import com.cineframe.app.ui.components.ShimmerBox
import com.cineframe.app.ui.theme.Black
import com.cineframe.app.ui.theme.Gold
import com.cineframe.app.ui.theme.Red
import com.cineframe.app.ui.theme.SurfaceHigh
import com.cineframe.app.ui.theme.TextMuted
import com.cineframe.app.ui.theme.TextPrimary

@Composable
fun DetailScreen(
    state: DetailState,
    posterUrl: (String?) -> String?,
    backdropUrl: (String?) -> String?,
    profileUrl: (String?) -> String?,
    stillUrl: (String?) -> String?,
    onBack: () -> Unit,
    onPlay: (season: Int, episode: Int) -> Unit,
    onOpenDetail: (MediaItem) -> Unit,
    onToggleWatchlist: () -> Unit,
    onSelectSeason: (Int) -> Unit,
    onRetryEpisodes: () -> Unit,
    onOpenPerson: (Int) -> Unit,
    onOpenTrailer: (String) -> Unit,
    onRetry: () -> Unit,
) {
    val detail = state.detail
    Box(
        Modifier
            .fillMaxSize()
            .background(Black)
    ) {
        if (detail == null) {
            if (state.error != null) {
                Column(Modifier.fillMaxSize()) {
                    Spacer(Modifier.height(80.dp))
                    ErrorState(state.error, onRetry)
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    ShimmerBox(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f),
                        corner = 0,
                    )
                    Spacer(Modifier.height(18.dp))
                    ShimmerBox(
                        Modifier
                            .padding(horizontal = 20.dp)
                            .fillMaxWidth(0.6f)
                            .height(28.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    ShimmerBox(
                        Modifier
                            .padding(horizontal = 20.dp)
                            .fillMaxWidth(0.9f)
                            .height(14.dp),
                    )
                }
            }
        } else {
            DetailContent(
                state = state,
                detail = detail,
                posterUrl = posterUrl,
                backdropUrl = backdropUrl,
                profileUrl = profileUrl,
                stillUrl = stillUrl,
                onPlay = onPlay,
                onOpenDetail = onOpenDetail,
                onToggleWatchlist = onToggleWatchlist,
                onSelectSeason = onSelectSeason,
                onRetryEpisodes = onRetryEpisodes,
                onOpenPerson = onOpenPerson,
                onOpenTrailer = onOpenTrailer,
            )
        }

        BackButton(onBack, Modifier.align(Alignment.TopStart))
    }
}

@Composable
private fun BackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .statusBarsPadding()
            .padding(12.dp)
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun DetailContent(
    state: DetailState,
    detail: MediaDetail,
    posterUrl: (String?) -> String?,
    backdropUrl: (String?) -> String?,
    profileUrl: (String?) -> String?,
    stillUrl: (String?) -> String?,
    onPlay: (season: Int, episode: Int) -> Unit,
    onOpenDetail: (MediaItem) -> Unit,
    onToggleWatchlist: () -> Unit,
    onSelectSeason: (Int) -> Unit,
    onRetryEpisodes: () -> Unit,
    onOpenPerson: (Int) -> Unit,
    onOpenTrailer: (String) -> Unit,
) {
    val context = LocalContext.current
    val history = state.history
    val resumeEpisode = if (detail.item.isTv && history != null && history.season == state.selectedSeason) history.episode else 0
    val playEpisode = resumeEpisode.takeIf { it > 0 } ?: 1

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 40.dp),
    ) {
        item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(300.dp)
            ) {
                AsyncImage(
                    model = backdropUrl(detail.item.backdropPath),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.5f to Black.copy(alpha = 0.35f),
                                1f to Black,
                            )
                        )
                )
                Row(
                    Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 16.dp, end = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircleAction(
                        icon = {
                            Icon(
                                if (state.inWatchlist) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = if (state.inWatchlist) "Remove from watchlist" else "Add to watchlist",
                                tint = if (state.inWatchlist) Red else Color.White,
                                modifier = Modifier.size(21.dp),
                            )
                        },
                        onClick = onToggleWatchlist,
                    )
                    CircleAction(
                        icon = {
                            Icon(
                                Icons.Rounded.Share,
                                contentDescription = "Share",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            val type = if (detail.item.isTv) "tv" else "movie"
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                this.type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "https://www.themoviedb.org/$type/${detail.item.id}")
                            }
                            context.startActivity(Intent.createChooser(intent, "Share ${detail.item.title}"))
                        },
                    )
                }
            }
        }

        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(
                    detail.item.title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    detail.item.year?.let {
                        Text(it, color = TextMuted, style = MaterialTheme.typography.labelLarge)
                    }
                    RatingPill(detail.item.voteAverage)
                    Text(
                        detail.item.mediaType.let { if (it == "tv") "Series" else "Movie" },
                        color = TextMuted,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    detail.runtime?.let {
                        Text(
                            if (detail.item.isTv) "${it}m / ep" else "${it / 60}h ${it % 60}m",
                            color = TextMuted,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                if (detail.genres.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(detail.genres) { genre ->
                            Box(
                                Modifier
                                    .clip(CircleShape)
                                    .background(SurfaceHigh)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(genre.name, color = TextMuted, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onPlay(state.selectedSeason, playEpisode) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Black),
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(vertical = 14.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (detail.item.isTv) {
                                if (resumeEpisode > 0) "Resume S${state.selectedSeason} E$resumeEpisode"
                                else "Play S${state.selectedSeason} E1"
                            } else "Play",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (detail.trailer != null) {
                        val trailer = detail.trailer
                        OutlinedButton(
                            onClick = { if (trailer != null) onOpenTrailer(trailer.key) },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                        ) {
                            Text("Trailer", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                if (detail.tagline?.isNotBlank() == true) {
                    Spacer(Modifier.height(20.dp))
                    Text(
                        "\"${detail.tagline}\"",
                        color = TextMuted,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
                if (detail.item.overview.isNotBlank()) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        detail.item.overview,
                        color = TextPrimary.copy(alpha = 0.86f),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }

        if (detail.cast.isNotEmpty()) {
            item {
                Spacer(Modifier.height(24.dp))
                SectionHeader("Cast")
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(detail.cast) { member ->
                        var avatarLoaded by remember(member.id, member.profilePath) { mutableStateOf(false) }
                        val initials = member.name.split(" ").filter { it.isNotBlank() }
                            .take(2).joinToString("") { it.first().uppercaseChar().toString() }
                        Column(
                            Modifier
                                .width(72.dp)
                                .clickable { onOpenPerson(member.id) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(SurfaceHigh),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!avatarLoaded) {
                                    Text(
                                        initials,
                                        color = TextMuted,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                AsyncImage(
                                    model = profileUrl(member.profilePath),
                                    contentDescription = member.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                    onState = { state ->
                                        if (state is AsyncImagePainter.State.Success) avatarLoaded = true
                                    },
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                member.name,
                                color = TextPrimary,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                            member.character?.takeIf { it.isNotBlank() }?.let {
                                Text(
                                    it,
                                    color = TextMuted,
                                    fontSize = 10.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (detail.item.isTv && state.seasons.isNotEmpty()) {
            item {
                Spacer(Modifier.height(22.dp))
                SectionHeader("Episodes", subtitle = "Season ${state.selectedSeason}")
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.seasons) { season ->
                        val selected = season.number == state.selectedSeason
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(if (selected) Color.White else SurfaceHigh)
                                .clickable { onSelectSeason(season.number) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                if (season.number == 0) "Specials" else "Season ${season.number}",
                                color = if (selected) Black else TextMuted,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }
            if (state.episodesLoading) {
                item {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator(strokeWidth = 2.dp, color = Color.White) }
                }
            } else if (state.episodesError != null) {
                item {
                    ErrorState(state.episodesError, onRetryEpisodes)
                }
            } else {
                items(state.episodes, key = { it.number }) { episode ->
                    EpisodeRow(
                        episode = episode,
                        stillUrl = stillUrl(episode.stillPath),
                        isCurrent = history?.season == state.selectedSeason && history.episode == episode.number,
                        onClick = { onPlay(state.selectedSeason, episode.number) },
                    )
                }
            }
        }

        if (detail.recommendations.isNotEmpty()) {
            item {
                Spacer(Modifier.height(24.dp))
                SectionHeader("More like this")
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(detail.recommendations, key = { "${it.mediaType}-${it.id}" }) { item ->
                        MediaCard(
                            item = item,
                            posterUrl = posterUrl(item.posterPath),
                            width = 116,
                            onClick = { onOpenDetail(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CircleAction(icon: @Composable () -> Unit, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { icon() }
}

@Composable
private fun EpisodeRow(
    episode: Episode,
    stillUrl: String?,
    isCurrent: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(112.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceHigh)
        ) {
            AsyncImage(
                model = stillUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "${episode.number}. ${episode.name}",
                color = if (isCurrent) Red else TextPrimary,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                episode.runtime?.let {
                    Text("${it}m", color = TextMuted, style = MaterialTheme.typography.labelMedium)
                }
                if (episode.voteAverage > 0) {
                    Text(
                        "★ ${String.format(java.util.Locale.US, "%.1f", episode.voteAverage)}",
                        color = Gold,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                if (isCurrent) {
                    Text("Last watched", color = Red, style = MaterialTheme.typography.labelMedium)
                }
            }
            if (episode.overview.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    episode.overview,
                    color = TextMuted,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
