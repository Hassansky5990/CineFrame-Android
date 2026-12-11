package com.cineframe.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cineframe.app.data.MediaItem
import com.cineframe.app.ui.theme.SmallShape
import com.cineframe.app.ui.theme.SurfaceHigh
import com.cineframe.app.ui.theme.TextMuted
import com.cineframe.app.ui.theme.TextPrimary

/**
 * Poster tile used in every horizontal shelf and grid. The image fades in,
 * the title is clamped, and the rating stays quiet until there is one.
 */
@Composable
fun MediaCard(
    item: MediaItem,
    posterUrl: String?,
    modifier: Modifier = Modifier,
    width: Int? = null,
    onClick: () -> Unit,
) {
    var failed by remember(posterUrl) { mutableStateOf(false) }
    val shape = SmallShape
    Column(
        modifier = modifier
            .then(if (width != null) Modifier.width(width.dp) else Modifier.fillMaxWidth())
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(shape)
                .background(SurfaceHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (posterUrl == null || failed) FrameMark(Modifier.fillMaxWidth(.42f).aspectRatio(1f), TextMuted)
            AsyncImage(
                model = posterUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onError = { failed = true },
            )
        }
        Spacer(Modifier.height(9.dp))
        Text(
            item.title,
            color = TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RatingPill(item.voteAverage)
            Text(
                item.year ?: if (item.isTv) "Series" else "Film",
                color = TextMuted,
                style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
    }
}
