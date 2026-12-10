package com.cineframe.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import coil.compose.AsyncImagePainter
import com.cineframe.app.data.MediaItem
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
    var loaded by remember(item.posterPath) { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .then(if (width != null) Modifier.width(width.dp) else Modifier.fillMaxWidth())
            .clip(shape)
            .clickable(onClick = onClick),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(shape)
                .background(SurfaceHigh)
                .border(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.08f), shape),
        ) {
            if (!loaded) ShimmerBox(Modifier.fillMaxSize(), corner = 14)
            AsyncImage(
                model = posterUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onState = { state ->
                    if (state is AsyncImagePainter.State.Success || state is AsyncImagePainter.State.Error) loaded = true
                },
            )
            if (item.voteAverage > 0) {
                RatingPill(
                    item.voteAverage,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(androidx.compose.ui.graphics.Color(0xCC000000))
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(9.dp))
        Text(
            item.title,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val meta = listOfNotNull(item.year, if (item.isTv) "Series" else "Movie")
            Text(
                meta.joinToString(" · "),
                color = TextMuted,
                style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
    }
}
