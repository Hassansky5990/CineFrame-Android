package com.cineframe.app.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cineframe.app.data.MediaItem
import com.cineframe.app.ui.theme.*

@Composable
fun MediaCard(item: MediaItem, posterUrl: String?, modifier: Modifier = Modifier, width: Int? = null, onClick: () -> Unit) {
    Column(modifier.then(if (width == null) Modifier.fillMaxWidth() else Modifier.width(width.dp))
        .clickable(role = Role.Button, onClick = onClick)) {
        FilmArt(posterUrl, Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(SmallShape).border(.7.dp, Hairline, SmallShape))
        Spacer(Modifier.height(8.dp))
        Text(item.title, color = TextPrimary, style = MaterialTheme.typography.titleMedium, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row(Modifier.fillMaxWidth().padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text(item.year ?: if (item.isTv) "Series" else "Film", color = TextMuted, style = MaterialTheme.typography.labelMedium)
            RatingPill(item.voteAverage)
        }
    }
}
