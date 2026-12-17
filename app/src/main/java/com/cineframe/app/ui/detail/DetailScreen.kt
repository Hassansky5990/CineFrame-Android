package com.cineframe.app.ui.detail

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cineframe.app.data.CastMember
import com.cineframe.app.data.Episode
import com.cineframe.app.data.MediaItem
import com.cineframe.app.ui.components.*
import com.cineframe.app.ui.theme.*

private enum class Notes(val label: String) { Story("Story"), Episodes("Episodes"), Cast("Cast") }

@Composable
fun DetailScreen(
    state: DetailState,
    posterUrl: (String?) -> String?, backdropUrl: (String?) -> String?, profileUrl: (String?) -> String?, stillUrl: (String?) -> String?,
    onBack: () -> Unit, onPlay: (Int, Int) -> Unit, onOpenDetail: (MediaItem) -> Unit, onToggleWatchlist: () -> Unit,
    onRate: (Int) -> Unit, onSelectSeason: (Int) -> Unit, onRetryEpisodes: () -> Unit, onOpenPerson: (Int) -> Unit,
    onOpenTrailer: (String) -> Unit, onRetry: () -> Unit,
    openEpisodes: Boolean = false,
) {
    val detail = state.detail
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().background(Paper).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            BackLink(onBack)
            Spacer(Modifier.weight(1f))
            if (detail != null) IconButton(onClick = {
                val type = if (detail.item.isTv) "tv" else "movie"
                val share = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "https://www.themoviedb.org/$type/${detail.item.id}")
                runCatching {
                    context.startActivity(Intent.createChooser(share, "Share ${detail.item.title}"))
                }
            }) { Icon(Icons.Rounded.Share, "Share", tint = Plum) }
        }
        if (detail == null) {
            if (state.error != null) ErrorState(state.error, onRetry)
            else Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PlaceholderBlock(Modifier.fillMaxWidth(.65f).height(32.dp))
                PlaceholderBlock(Modifier.fillMaxWidth().aspectRatio(2.2f))
            }
            return@Column
        }

        val item = detail.item
        val panels = buildList {
            add(Notes.Story)
            if (item.isTv && state.seasons.isNotEmpty()) add(Notes.Episodes)
            if (detail.cast.isNotEmpty()) add(Notes.Cast)
        }
        var picked by rememberSaveable(item.mediaType, item.id, openEpisodes) {
            mutableStateOf(if (openEpisodes && Notes.Episodes in panels) Notes.Episodes else Notes.Story)
        }
        val panel = picked.takeIf { it in panels } ?: Notes.Story
        val history = state.history
        val resume = history?.takeIf { item.isTv && it.season == state.selectedSeason && it.episode > 0 }
        val playLabel = when {
            resume != null -> "Resume S${resume.season} E${resume.episode}"
            item.isTv -> "Play S${state.selectedSeason} E1"
            (history?.progressSeconds ?: 0) > 0 -> "Resume film"
            else -> "Play film"
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            item(key = "title") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(listOfNotNull(if (item.isTv) "Series" else "Film", item.year, detail.runtime?.let {
                        if (item.isTv) "$it min per episode" else "$it min" }).joinToString(", "), color = MutedInk,
                        style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                    Text(item.title, Modifier.semantics { heading() }, color = Ink, style = MaterialTheme.typography.displayLarge,
                        textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    if (detail.genres.isNotEmpty()) Text(detail.genres.joinToString(", ") { it.name }, color = MutedInk,
                        style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                }
                if (item.backdropPath != null) FilmArt(backdropUrl(item.backdropPath), Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                    .heightIn(max = 288.dp).aspectRatio(2.3f).clip(SoftShape))
                else if (item.posterPath != null) Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                    FilmArt(posterUrl(item.posterPath), Modifier.size(100.dp, 150.dp).clip(SmallShape))
                }
                BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 4.dp)) {
                    val play: @Composable (Modifier) -> Unit = { mod ->
                        Button(onClick = { onPlay(state.selectedSeason, resume?.episode ?: 1) }, modifier = mod, shape = PillShape) {
                            Icon(Icons.Rounded.PlayArrow, null, Modifier.size(19.dp)); Text(playLabel, Modifier.padding(start = 5.dp))
                        }
                    }
                    val save: @Composable (Modifier) -> Unit = { mod ->
                        OutlinedButton(onClick = onToggleWatchlist, modifier = mod, shape = PillShape) {
                            Icon(if (state.inWatchlist) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = if (state.inWatchlist) "Remove from watchlist" else "Add to watchlist", modifier = Modifier.size(18.dp))
                            Text(if (state.inWatchlist) "Saved" else "Save", Modifier.padding(start = 5.dp))
                        }
                    }
                    if (maxWidth < 275.dp || LocalDensity.current.fontScale > 1.4f) Column(Modifier.fillMaxWidth()) {
                        play(Modifier.fillMaxWidth()); save(Modifier.fillMaxWidth())
                    } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        play(Modifier.weight(1f)); save(Modifier)
                    }
                }
                detail.trailer?.let { trailer -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(onClick = { onOpenTrailer(trailer.key) }) { Text("Watch trailer") }
                } }
            }
            item(key = "sections") {
                HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = Hairline)
                LazyRow(Modifier.fillMaxWidth().selectableGroup(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
                    items(panels) { part -> ChoiceTab(part.label, panel == part, { picked = part }) }
                }
            }
            when (panel) {
                Notes.Story -> item(key = "story") {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        detail.tagline?.takeIf(String::isNotBlank)?.let { Text(it, color = Plum, style = MaterialTheme.typography.displayMedium) }
                        var synopsisExpanded by rememberSaveable { mutableStateOf(false) }
                        val synopsis = item.overview.ifBlank { "There's no synopsis for this title yet." }
                        val showMore = synopsis.length > 220 && !synopsisExpanded
                        Text(if (showMore) "${synopsis.take(220).trimEnd()}…" else synopsis,
                            color = Ink, style = MaterialTheme.typography.bodyLarge,
                            maxLines = if (showMore) 4 else Int.MAX_VALUE)
                        if (showMore) {
                            TextButton(onClick = { synopsisExpanded = true }) {
                                Text("Show more", color = Plum, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RatingPill(item.voteAverage)
                            Spacer(Modifier.weight(1f))
                            Text(when (state.userRating) { 1 -> "Liked"; -1 -> "Disliked"; else -> "Your rating" },
                                color = MutedInk, style = MaterialTheme.typography.labelMedium)
                            IconToggleButton(checked = state.userRating == 1, onCheckedChange = { onRate(1) }) {
                                Icon(Icons.Rounded.ThumbUp, "Like this title", tint = if (state.userRating == 1) Plum else MutedInk)
                            }
                            IconToggleButton(checked = state.userRating == -1, onCheckedChange = { onRate(-1) }) {
                                Icon(Icons.Rounded.ThumbDown, "Dislike this title", tint = if (state.userRating == -1) Red else MutedInk)
                            }
                        }
                    }
                }
                Notes.Cast -> itemsIndexed(
                    detail.cast,
                    key = { index, member -> "cast-$index-${member.id}-${member.character.orEmpty()}" },
                ) { _, member ->
                    CreditLine(member, profileUrl(member.profilePath)) { onOpenPerson(member.id) }
                }
                Notes.Episodes -> {
                    item(key = "seasons") {
                        LazyRow(Modifier.selectableGroup(), contentPadding = PaddingValues(horizontal = 16.dp)) {
                            items(state.seasons, key = { it.number }) { season ->
                                ChoiceTab("Season ${season.number}", season.number == state.selectedSeason, { onSelectSeason(season.number) })
                            }
                        }
                    }
                    when {
                        state.episodesLoading -> item { LinearProgressIndicator(Modifier.fillMaxWidth().padding(20.dp)) }
                        state.episodesError != null -> item { ErrorState(state.episodesError, onRetryEpisodes) }
                        state.episodes.isEmpty() -> item { EmptyState("No episodes listed", "Try another season or check back later.") }
                        else -> items(state.episodes, key = { "ep-${state.selectedSeason}-${it.number}" }) { ep ->
                            EpisodeRow(ep, stillUrl(ep.stillPath), resume?.episode == ep.number) { onPlay(state.selectedSeason, ep.number) }
                        }
                    }
                }
            }
            if (detail.recommendations.isNotEmpty()) item(key = "recommendations") {
                SectionHeader("More like this")
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(detail.recommendations, key = { "${it.mediaType}-${it.id}" }) { media ->
                        MediaCard(media, posterUrl(media.posterPath), width = 128) { onOpenDetail(media) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreditLine(member: CastMember, image: String?, onOpen: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CreditPortrait(member.name, image, Modifier.size(46.dp, 58.dp).clip(SmallShape))
        Column(Modifier.weight(1f)) {
            Text(member.name, color = Ink, style = MaterialTheme.typography.titleMedium)
            member.character?.takeIf(String::isNotBlank)?.let { Text(it, color = MutedInk, style = MaterialTheme.typography.bodyMedium) }
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MutedInk)
    }
    HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = Hairline)
}

@Composable
private fun EpisodeRow(ep: Episode, image: String?, current: Boolean, onPlay: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onPlay).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(contentAlignment = Alignment.Center) {
            FilmArt(image, Modifier.size(96.dp, 64.dp).clip(SmallShape))
            Icon(Icons.Rounded.PlayArrow, null, Modifier.size(28.dp).background(Velvet.copy(alpha = .88f), CircleShape).padding(4.dp), tint = Enamel)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(listOfNotNull("Episode ${ep.number}", ep.runtime?.let { "$it min" }, "Last watched".takeIf { current }).joinToString(" · "),
                color = if (current) Plum else MutedInk, style = MaterialTheme.typography.labelMedium)
            Text(ep.name, color = Ink, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (ep.overview.isNotBlank()) Text(ep.overview, color = MutedInk, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            RatingPill(ep.voteAverage)
        }
    }
}
