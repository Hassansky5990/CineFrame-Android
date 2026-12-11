package com.cineframe.app.data

import org.junit.Assert.*
import org.junit.Test

class AiringWindowTest {
    private val window = AiringWindow("2026-12-05", "2026-12-11")
    private val show = MediaItem(1, "tv", "Series")
    private val history = HistoryEntry(show, 1, 10)
    private val aired = NextEpisode(2, 1, "2026-12-10", "Premiere")

    @Test fun `last aired still surfaces when TMDB has already rolled the next pointer forward`() {
        val detail = MediaDetail(show, lastAired = aired, nextEpisode = aired.copy(episode = 2, airDate = "2026-12-17"))
        assertEquals(aired, window.unwatched(detail, history))
        assertNull(window.unwatched(detail, history.copy(season = 2, episode = 1)))
    }

    @Test fun `old specials undated and future episodes never trigger a notification`() {
        listOf(aired.copy(airDate = "2026-01-01"), aired.copy(airDate = null), aired.copy(season = 0), aired.copy(airDate = "2026-12-12")).forEach {
            assertNull(window.unwatched(MediaDetail(show, lastAired = it), history))
        }
    }
}
