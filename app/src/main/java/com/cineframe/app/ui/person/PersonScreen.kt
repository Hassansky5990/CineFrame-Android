package com.cineframe.app.ui.person

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cineframe.app.data.MediaItem
import com.cineframe.app.ui.components.*
import com.cineframe.app.ui.theme.*

@Composable
fun PersonScreen(state: PersonState, posterUrl: (String?) -> String?, profileUrl: (String?) -> String?,
    onBack: () -> Unit, onOpenDetail: (MediaItem) -> Unit, onRetry: () -> Unit) {
    val person = state.person
    Column(Modifier.fillMaxSize().background(Paper).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            BackLink(onBack); Spacer(Modifier.weight(1f))
            Text("Cast & credits", color = MutedInk, style = MaterialTheme.typography.labelMedium)
        }
        when {
            state.loading -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PlaceholderBlock(Modifier.fillMaxWidth().height(160.dp)); PlaceholderBlock(Modifier.fillMaxWidth(.65f).height(20.dp))
            }
            state.error != null && person == null -> ErrorState(state.error, onRetry)
            person != null -> LazyVerticalGrid(columns = GridCells.Adaptive(132.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.fillMaxWidth().background(Blush, CardShape).padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        CreditPortrait(person.name, profileUrl(person.profilePath), Modifier.size(88.dp, 108.dp)
                            .clip(RoundedCornerShape(topStart = 44.dp, topEnd = 44.dp, bottomStart = 8.dp, bottomEnd = 8.dp)))
                        Text(person.name, Modifier.semantics { heading() }, color = Ink, style = MaterialTheme.typography.displayMedium, textAlign = TextAlign.Center)
                        person.knownFor?.let { Text(it, color = Plum, style = MaterialTheme.typography.labelLarge) }
                        val born = listOfNotNull(person.birthday?.let { "Born $it" }, person.placeOfBirth).joinToString(", ")
                        if (born.isNotBlank()) Text(born, color = MutedInk, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    }
                }
                if (person.biography.isNotBlank()) item(span = { GridItemSpan(maxLineSpan) }) {
                    var expanded by rememberSaveable(person.id) { mutableStateOf(false) }
                    var clipped by remember(person.id) { mutableStateOf(false) }
                    Column {
                        Text(person.biography, color = Ink, style = MaterialTheme.typography.bodyLarge,
                            maxLines = if (expanded) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis,
                            onTextLayout = { if (!expanded) clipped = it.hasVisualOverflow })
                        if (clipped || expanded) TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Show less" else "Read biography") }
                    }
                }
                if (person.filmography.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Filmography", Modifier.weight(1f).semantics { heading() }, color = Ink, style = MaterialTheme.typography.titleLarge)
                            Text("${person.filmography.size} titles", color = MutedInk, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    items(person.filmography, key = { "${it.mediaType}-${it.id}" }) { item ->
                        MediaCard(item, posterUrl(item.posterPath)) { onOpenDetail(item) }
                    }
                } else item(span = { GridItemSpan(maxLineSpan) }) { EmptyState("No filmography", "TMDB has no credits listed yet.") }
            }
        }
    }
}
