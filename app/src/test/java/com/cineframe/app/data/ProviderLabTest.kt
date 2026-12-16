package com.cineframe.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderLabTest {

    @Test
    fun `every category matches the playback kind the player uses`() {
        assertEquals(4, LabCategory.entries.size)
        assertEquals(4, LabCategory.entries.map { it.key }.distinct().size)
        LabCategory.entries.forEach { category ->
            assertEquals(category.kind, PlaybackKind.forItem(category.item))
            assertEquals(category, LabCategory.byKey(category.key))
        }
        assertEquals(PlaybackKind.Movie, LabCategory.Film.kind)
        assertEquals(PlaybackKind.Series, LabCategory.Series.kind)
        assertEquals(PlaybackKind.AnimatedSeries, LabCategory.AnimeSeries.kind)
        assertEquals(PlaybackKind.AnimatedMovie, LabCategory.AnimeFilm.kind)
    }

    @Test
    fun `categories use the benchmark titles`() {
        assertEquals(157336, LabCategory.Film.item.id)
        assertEquals("movie", LabCategory.Film.item.mediaType)
        assertEquals(1396, LabCategory.Series.item.id)
        assertEquals("tv", LabCategory.Series.item.mediaType)
        assertEquals(1429, LabCategory.AnimeSeries.item.id)
        assertEquals(129, LabCategory.AnimeFilm.item.id)
        assertEquals(1, LabCategory.Series.season)
        assertEquals(1, LabCategory.Series.episode)
        assertEquals(1, LabCategory.AnimeSeries.season)
        assertEquals(1, LabCategory.AnimeSeries.episode)
        assertTrue(16 in LabCategory.AnimeSeries.item.genreIds)
        assertTrue(16 in LabCategory.AnimeFilm.item.genreIds)
    }

    @Test
    fun `the plan covers every applicable provider with built playback urls`() {
        for (category in LabCategory.entries) {
            val expected = Providers.catalog.filter { it.appliesTo(category.item) }
            val plan = ProviderLab.plan(category)
            assertEquals(expected.size, plan.size)
            assertEquals(expected.map { it.id }, plan.map { it.provider.id })
            plan.forEach { probe ->
                assertTrue(probe.url.startsWith("https://"))
                assertFalse(probe.url.contains("startAt="))
            }
        }
        val film = ProviderLab.plan(LabCategory.Film).first { it.provider.id == "cinesrc" }
        assertEquals("https://cinesrc.st/embed/movie/157336", film.url)
        val series = ProviderLab.plan(LabCategory.Series).first { it.provider.id == "cinesrc" }
        assertEquals("https://cinesrc.st/embed/tv/1396?s=1&e=1&autonext=false", series.url)
        val anime = ProviderLab.plan(LabCategory.AnimeSeries).first { it.provider.id == "aniflow" }
        assertTrue(anime.url.contains("japanese"))
        val filmAniflow = ProviderLab.plan(LabCategory.Film).first { it.provider.id == "aniflow" }
        assertTrue(filmAniflow.url.contains("english"))
    }

    @Test
    fun `classification uses the five and twelve second boundaries`() {
        assertEquals(LabOutcome.Fast, ProviderLab.classify(1_500))
        assertEquals(LabOutcome.Fast, ProviderLab.classify(5_000))
        assertEquals(LabOutcome.Slow, ProviderLab.classify(5_001))
        assertEquals(LabOutcome.Slow, ProviderLab.classify(12_000))
        assertEquals(LabOutcome.NoPlayback, ProviderLab.classify(12_001))
        assertEquals(LabOutcome.NoPlayback, ProviderLab.classify(0))
        assertEquals(LabOutcome.NoPlayback, ProviderLab.classify(-5))
        assertEquals(LabOutcome.Fast, ProviderLab.classify(ProviderLab.FAST_MS))
        assertEquals(LabOutcome.Slow, ProviderLab.classify(ProviderLab.SLOW_MS))
        assertEquals(12_000L, ProviderLab.TIMEOUT_MS)
        assertTrue(ProviderLab.classify(3_000).confirmed)
        assertFalse(ProviderLab.classify(13_000).confirmed)
    }

    @Test
    fun `ranking puts confirmed fast playback first and failures last`() {
        val report = LabReport(
            category = LabCategory.Film,
            checkedAt = 1_700_000_000_000,
            results = listOf(
                LabResult("cinesrc", LabOutcome.Unreachable),
                LabResult("vidora", LabOutcome.Slow, 7_400),
                LabResult("shuttletv", LabOutcome.Fast, 4_200),
                LabResult("vidzee", LabOutcome.NoPlayback),
                LabResult("vixsrc", LabOutcome.Fast, 2_100),
            ),
        )
        assertEquals(listOf("vixsrc", "shuttletv", "vidora", "vidzee", "cinesrc"), report.ranked().map { it.provider })
        assertEquals("vixsrc", report.fastest()?.provider)
        assertEquals(2, report.fastCount)
        assertEquals(1, report.slowCount)
        assertEquals(2, report.failedCount)
        assertTrue(report.fastest()!!.outcome.confirmed)
        assertFalse(report.resultFor("cinesrc")!!.outcome.confirmed)
        assertEquals(LabResult("vidora", LabOutcome.Slow, 7_400), report.resultFor("vidora"))
    }

    @Test
    fun `a report with no confirmed playback has no fastest server`() {
        val report = LabReport(
            category = LabCategory.Series,
            checkedAt = 0,
            results = listOf(
                LabResult("cinesrc", LabOutcome.NoPlayback),
                LabResult("vidora", LabOutcome.Unreachable),
                LabResult("vidzee", LabOutcome.Unreachable, 0),
            ),
        )
        assertNull(report.fastest())
        assertEquals(listOf("cinesrc", "vidora", "vidzee"), report.ranked().map { it.provider })
    }

    @Test
    fun `only fast and slow outcomes count as confirmed playback`() {
        assertTrue(LabOutcome.Fast.confirmed)
        assertTrue(LabOutcome.Slow.confirmed)
        assertFalse(LabOutcome.NoPlayback.confirmed)
        assertFalse(LabOutcome.Unreachable.confirmed)
    }

    @Test
    fun `latency formatting is readable for fast and slow results`() {
        assertEquals("0.0 s", ProviderLab.formatLatency(0))
        assertEquals("2.4 s", ProviderLab.formatLatency(2_350))
        assertEquals("5.0 s", ProviderLab.formatLatency(5_000))
        assertEquals("12.0 s", ProviderLab.formatLatency(12_000))
    }

    @Test
    fun `a quick plan measures only the chosen providers`() {
        val target = LabTarget.of(LabCategory.AnimeSeries)
        val quick = Providers.catalog.take(6)
        val plan = ProviderLab.plan(target, quick)
        assertEquals(6, plan.size)
        assertEquals(quick.map { it.id }, plan.map { it.provider.id })
        assertTrue(plan.all { it.url.startsWith("https://") })
        assertEquals(LabCategory.AnimeSeries.key, target.key)
        assertEquals(PlaybackKind.AnimatedSeries, target.kind)
    }

    @Test
    fun `a title target uses the player playback kind and a stable key`() {
        val animeFilm = LabTarget.title(MediaItem(id = 129, mediaType = "movie", title = "Spirited Away", genreIds = listOf(16)), 0, 0)
        assertEquals(PlaybackKind.AnimatedMovie, animeFilm.kind)
        assertEquals(1, animeFilm.season)
        assertEquals(1, animeFilm.episode)
        assertEquals("title:movie:129:original", animeFilm.key)
        assertEquals("title:movie:129:dub",
            LabTarget.title(MediaItem(id = 129, mediaType = "movie", title = "Spirited Away"), 1, 1,
                AudioTrack.EnglishDub).key)
        assertNull(animeFilm.category)
        assertEquals(LabScope.Quick, LabReport(LabCategory.Film, 0, emptyList(), LabScope.Quick).scope)
        assertEquals(LabScope.Full, LabScope.byKey("not-a-scope"))
    }

    @Test
    fun `stored outcome keys round trip and stay distinct`() {
        assertEquals(LabOutcome.entries.size, LabOutcome.entries.map { it.key }.distinct().size)
        LabOutcome.entries.forEach { outcome -> assertEquals(outcome, LabOutcome.byKey(outcome.key)) }
        assertNull(LabOutcome.byKey("Fast"))
        assertNull(LabOutcome.byKey(""))
        assertTrue(LabOutcome.byKey("fast")!!.confirmed)
        assertFalse(LabOutcome.byKey("unreachable")!!.confirmed)
    }

    @Test
    fun `a board ranks its own results without a saved report`() {
        val board = LabBoard(
            key = "film",
            label = "Films",
            checkedAt = 5,
            results = listOf(
                LabResult("vidora", LabOutcome.Slow, 8_000),
                LabResult("cinesrc", LabOutcome.Fast, 3_000),
                LabResult("vixsrc", LabOutcome.NoPlayback),
            ),
        )
        assertEquals(listOf("cinesrc", "vidora", "vixsrc"), board.ranked().map { it.provider })
        assertEquals("cinesrc", board.fastest()?.provider)
        assertEquals(3_000L, board.fastest()!!.latencyMs)
    }
}
