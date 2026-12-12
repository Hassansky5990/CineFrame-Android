package com.cineframe.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProvidersTest {

    private val movie = MediaItem(id = 550, mediaType = "movie", title = "Fight Club")
    private val show = MediaItem(id = 1396, mediaType = "tv", title = "Breaking Bad")

    @Test
    fun `movie urls carry the tmdb id`() {
        assertEquals("https://vixsrc.to/movie/550", Providers.build("vixsrc", movie, 1, 1, 0))
        assertEquals("https://vidlink.pro/movie/550?autoplay=true", Providers.build("vidlink", movie, 1, 1, 0))
    }

    @Test
    fun `tv urls carry season and episode`() {
        assertEquals("https://vixsrc.to/tv/1396/2/5", Providers.build("vixsrc", show, 2, 5, 0))
    }

    @Test
    fun `resume seconds are passed to providers that support it`() {
        val url = Providers.build("vidlink", movie, 1, 1, 120)
        assertTrue(url.contains("startAt=120"))
    }

    @Test
    fun `resume seconds are ignored by providers that cannot seek`() {
        val url = Providers.build("vidzee", movie, 1, 1, 120)
        assertFalse(url.contains("startAt"))
    }

    @Test
    fun `short resume positions are not forwarded`() {
        val url = Providers.build("vidlink", movie, 1, 1, 10)
        assertFalse(url.contains("startAt"))
    }

    @Test
    fun `season and episode are clamped to at least one`() {
        assertEquals("https://vixsrc.to/tv/1396/1/1", Providers.build("vixsrc", show, 0, -3, 0))
    }

    @Test
    fun `unknown provider ids fall back to the first provider`() {
        assertEquals(Providers.defaultOrder.first(), Providers.byId("does-not-exist").id)
    }

    @Test
    fun `every provider builds a url for movies and shows`() {
        Providers.allProviders().forEach { provider ->
            assertTrue(provider.build(movie, 1, 1, 0).startsWith("https://"))
            assertTrue(provider.build(show, 1, 1, 0).startsWith("https://"))
        }
    }

    @Test fun `confirmed playback outranks an untried server and a recent failure is demoted`() {
        val stats = mapOf("vidlink" to ProviderStat(ok = 2, lastLatencyMs = 2000),
            "vidzee" to ProviderStat(ok = 5, consecutiveBad = 1, lastLatencyMs = 40))
        val order = Providers.ordered { stats[it] ?: ProviderStat() }.map { it.id }
        assertEquals("vidlink", order.first())
        assertEquals("vidzee", order.last())
        assertEquals(Providers.defaultOrder.filter { it !in stats }, order.filter { it !in stats })
    }

    @Test fun `an untried server is preferred to one with a slow playback start`() {
        val stats = mapOf("vidlink" to ProviderStat(ok = 1, lastLatencyMs = 5_000),
            "vidzee" to ProviderStat(ok = 3, lastLatencyMs = 5_001))
        val order = Providers.ordered { stats[it] ?: ProviderStat() }.map { it.id }
        assertEquals("vidlink", order.first())
        assertEquals("vidzee", order.last())
    }

    @Test fun `film series and animation histories do not overlap`() {
        val animation = listOf(16)
        assertEquals(PlaybackKind.Movie, PlaybackKind.forItem(movie))
        assertEquals(PlaybackKind.Series, PlaybackKind.forItem(show))
        assertEquals(PlaybackKind.AnimatedMovie, PlaybackKind.forItem(movie.copy(genreIds = animation)))
        assertEquals(PlaybackKind.AnimatedSeries, PlaybackKind.forItem(show.copy(genreIds = animation)))
        assertEquals(4, PlaybackKind.entries.map { it.storageKey }.distinct().size)
    }

    @Test fun `the expired 2Embed mirror is not a playback option`() {
        assertFalse("2embedskin" in Providers.defaultOrder)
        assertFalse(Providers.allProviders().any { "2embed.skin" in it.build(movie, 1, 1, 0) })
    }

    @Test fun `CineSrc is offered for Japanese animated films only`() {
        val animeFilm = movie.copy(id = 129, title = "Spirited Away", genreIds = listOf(16), originalLanguage = "ja")
        val animeSeries = show.copy(genreIds = listOf(16), originalLanguage = "ja")
        assertEquals("cinesrc", Providers.ordered(animeFilm) { ProviderStat() }.first().id)
        for (unsupported in listOf(null, movie, show, animeSeries, animeFilm.copy(genreIds = emptyList()),
            animeFilm.copy(originalLanguage = null), animeFilm.copy(originalLanguage = "en"))) {
            assertFalse(Providers.allProviders(unsupported).any { it.id == "cinesrc" })
        }
        assertEquals(Providers.defaultOrder.first(), Providers.byId("cinesrc", show).id)
    }

    @Test fun `CineSrc uses the tested movie path and documented resume options`() {
        val animeFilm = movie.copy(id = 129, genreIds = listOf(16), originalLanguage = "ja")
        assertEquals("https://cinesrc.st/embed/movie/129", Providers.build("cinesrc", animeFilm, 1, 1, 0))
        assertEquals("https://cinesrc.st/embed/movie/129?t=92&continueprompt=false", Providers.build("cinesrc", animeFilm, 1, 1, 92))
    }

    @Test fun `CineSrc yields to healthier choices on this device`() {
        val animeFilm = movie.copy(id = 129, genreIds = listOf(16), originalLanguage = "ja")
        val rank = Providers.ordered(animeFilm) { id ->
            when (id) {
                "cinesrc" -> ProviderStat(consecutiveBad = 1)
                "vixsrc" -> ProviderStat(ok = 1, lastLatencyMs = 2_700)
                else -> ProviderStat()
            }
        }
        assertEquals("vixsrc", rank.first().id)
        assertEquals("cinesrc", rank.last().id)
    }
}
