package com.cineframe.app.ui.person

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import com.cineframe.app.data.MediaItem
import com.cineframe.app.ui.components.EmptyState
import com.cineframe.app.ui.components.ErrorState
import com.cineframe.app.ui.components.MediaCard
import com.cineframe.app.ui.components.SectionHeader
import com.cineframe.app.ui.components.ShimmerBox
import com.cineframe.app.ui.theme.Black
import com.cineframe.app.ui.theme.SurfaceHigh
import com.cineframe.app.ui.theme.TextMuted
import com.cineframe.app.ui.theme.TextPrimary

@Composable
fun PersonScreen(
    state: PersonState,
    posterUrl: (String?) -> String?,
    profileUrl: (String?) -> String?,
    onBack: () -> Unit,
    onOpenDetail: (MediaItem) -> Unit,
    onRetry: () -> Unit,
) {
    val person = state.person
    Column(
        Modifier
            .fillMaxSize()
            .background(Black)
            .statusBarsPadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .padding(start = 4.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(SurfaceHigh),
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
            Text(
                "Person",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                modifier = Modifier.padding(start = 10.dp),
            )
        }

        when {
            state.loading -> Column(Modifier.padding(20.dp)) {
                ShimmerBox(
                    Modifier
                        .size(110.dp),
                    corner = 16,
                )
                Spacer(Modifier.height(16.dp))
                ShimmerBox(
                    Modifier
                        .fillMaxWidth(0.6f)
                        .height(26.dp),
                )
            }

            state.error != null && person == null -> ErrorState(state.error, onRetry)

            person != null -> LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    PersonHeader(person = person, profileUrl = profileUrl(person.profilePath))
                }
                if (person.biography.isNotBlank()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            person.biography,
                            color = TextPrimary.copy(alpha = 0.86f),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                if (person.filmography.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(Modifier.padding(start = 4.dp, top = 8.dp)) {
                            Text("Filmography", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            Text(
                                "${person.filmography.size} titles",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextMuted,
                            )
                        }
                    }
                    items(person.filmography, key = { "${it.mediaType}-${it.id}" }) { item ->
                        MediaCard(item = item, posterUrl = posterUrl(item.posterPath), onClick = { onOpenDetail(item) })
                    }
                } else {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyState(
                            title = "No filmography",
                            message = "TMDB has no credits listed for this person yet.",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonHeader(person: com.cineframe.app.data.PersonDetail, profileUrl: String?) {
    var loaded by remember(person.id, person.profilePath) { mutableStateOf(false) }
    val initials = person.name.split(" ").filter { it.isNotBlank() }
        .take(2).joinToString("") { it.first().uppercaseChar().toString() }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Box(
            Modifier
                .size(104.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(SurfaceHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (!loaded) {
                Text(
                    initials,
                    color = TextMuted,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            AsyncImage(
                model = profileUrl,
                contentDescription = person.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onState = { state ->
                    if (state is AsyncImagePainter.State.Success) loaded = true
                },
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                person.name,
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
            )
            person.knownFor?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, color = TextMuted, style = MaterialTheme.typography.labelLarge)
            }
            person.birthday?.let {
                Spacer(Modifier.height(10.dp))
                Text("Born $it", color = TextMuted, style = MaterialTheme.typography.bodyMedium)
            }
            person.placeOfBirth?.let {
                Spacer(Modifier.height(2.dp))
                Text(it, color = TextMuted, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
