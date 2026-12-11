package com.cineframe.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cineframe.app.data.MediaItem
import com.cineframe.app.ui.home.FeatureTicket
import com.cineframe.app.ui.search.SearchScreen
import com.cineframe.app.ui.search.SearchState
import com.cineframe.app.ui.theme.CineFrameTheme
import com.cineframe.app.ui.theme.Paper

@Preview(name = "Search • phone", widthDp = 360, heightDp = 640)
@Preview(name = "Search • tablet", widthDp = 840, heightDp = 500)
@Composable
private fun SearchIndex() = CineFrameTheme {
    SearchScreen(SearchState(), { null }, {}, {}, {}, {}, {}, {}, {}, {})
}

@Preview(name = "Feature • narrow phone", widthDp = 320)
@Preview(name = "Feature • large text", widthDp = 360, fontScale = 1.6f)
@Composable
private fun FeatureWithLongTitle() = CineFrameTheme {
    Box(Modifier.background(Paper).padding(16.dp)) {
        FeatureTicket(MediaItem(id = 28162, mediaType = "movie", title = "A Matter of Life and Death", releaseDate = "1946-12-15"),
            poster = null, still = null, onOpen = {}, onPlay = {})
    }
}
