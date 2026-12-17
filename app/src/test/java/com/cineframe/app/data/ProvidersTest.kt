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
    fun `the playback catalog contains 35 distinct providers`() {
        val catalog = Providers.catalog
        assertEquals(35, catalog.size)
        assertEquals(35, catalog.map { it.id }.distinct().size)
        catalog.forEach { provider ->
            assertTrue(provider.build(movie, 1, 1, 0).startsWith("https://"))
            assertTrue(provider.build(show, 2, 5, 0).startsWith("https://"))
        }
    }

    @Test
    fun `the expanded routes match the benchmarked urls`() {
        assertEquals("https://autoembed.me/tv/tmdb/1396-2-5?autoplay=1", Providers.build("autoembed", show, 2, 5, 0))
        assertEquals("https://stellar.rip/en/watch/embed/tv/1396-2-5", Providers.build("stellar", show, 2, 5, 0))
        assertEquals("https://primesrc.me/embed/tv?tmdb=1396&season=2&episode=5", Providers.build("primesrc", show, 2, 5, 0))
        assertEquals("https://player.embedheaven.st/tv/1396/2/5?autoplay=1&showServersTab=0", Providers.build("embedheaven", show, 2, 5, 0))
        assertEquals("https://shuttletv.pk/watch/1396?s=2&e=5", Providers.build("shuttletv", show, 2, 5, 0))
        assertEquals("https://www.2embed.cc/embedtv/1396&s=2&e=5", Providers.build("2embedcc", show, 2, 5, 0))
    }

    @Test
    fun `anime titles request the Japanese audio track`() {
        val anime = movie.copy(id = 129, genreIds = listOf(16))
        assertEquals(
            "https://api.aniflow.cc/embed/movie/129/audio=%22japanese%22",
            Providers.build("aniflow", anime, 1, 1, 0),
        )
        assertEquals(
            "https://api.aniflow.cc/embed/movie/550/audio=%22english%22",
            Providers.build("aniflow", movie, 1, 1, 0),
        )
    }

    @Test
    fun `a dub request reaches the audio capable embed`() {
        val anime = movie.copy(id = 129, genreIds = listOf(16), originalLanguage = "ja")
        assertEquals(
            "https://api.aniflow.cc/embed/movie/129/audio=%22english%22",
            Providers.build("aniflow", anime, 1, 1, 0, AudioTrack.EnglishDub),
        )
        // An embed without an audio parameter ignores the request instead of corrupting the url.
        assertEquals("https://vixsrc.to/movie/550", Providers.build("vixsrc", movie, 1, 1, 0, AudioTrack.EnglishDub))
    }

    @Test
    fun `the original track follows the title language`() {
        val anime = movie.copy(id = 129, genreIds = listOf(16), originalLanguage = "ja")
        val french = movie.copy(originalLanguage = "fr")
        assertTrue(Providers.build("aniflow", anime, 1, 1, 0, AudioTrack.Original).contains("japanese"))
        assertTrue(Providers.build("aniflow", french, 1, 1, 0, AudioTrack.Original).contains("english"))
    }

    @Test
    fun `subtitle hints are only sent to embeds that accept them`() {
        assertEquals(
            "https://vidsrc.to/embed/movie/550?ds_lang=en",
            Providers.build("vidsrcto", movie, 1, 1, 0, subtitle = SubtitleTrack.English),
        )
        assertEquals(
            "https://vidsrc.sh/embed/movie/550?autoplay=1&ds_lang=ar",
            Providers.build("vidsrcsh", movie, 1, 1, 0, subtitle = SubtitleTrack.Arabic),
        )
        // Auto sends nothing, and unsupported embeds keep their plain url.
        assertEquals("https://vidsrc.to/embed/movie/550", Providers.build("vidsrcto", movie, 1, 1, 0))
        assertEquals(
            "https://vixsrc.to/movie/550",
            Providers.build("vixsrc", movie, 1, 1, 0, subtitle = SubtitleTrack.English),
        )
    }

    @Test
    fun `only evidenced embeds advertise track support`() {
        assertEquals(
            listOf("aniflow", "1337embed", "anikino", "braflix", "vidsrcparty", "moviepire"),
            Providers.audioProviders.map { it.id },
        )
        assertEquals(listOf("vidsrcto", "vidsrcsh"), Providers.subtitleProviders.map { it.id })
    }

    @Test
    fun `dub requests only use audio capable servers`() {
        val order = Providers.ordered({ ProviderStat() }, AudioTrack.EnglishDub).map { it.id }
        assertEquals(
            listOf("aniflow", "1337embed", "anikino", "braflix", "vidsrcparty", "moviepire"),
            order,
        )
        // Original audio keeps the whole ladder.
        assertEquals(35, Providers.ordered({ ProviderStat() }).size)
    }

    @Test fun `best six are the leading catalog entries`() {
        assertEquals(
            listOf("cinesrc", "shuttletv", "vidora", "vidzee", "vixsrc", "vidlink"),
            Providers.bestSix,
        )
        assertEquals(6, Providers.bestSix.distinct().size)
        assertEquals(Providers.catalog.take(6).map { it.id }, Providers.bestSix)
        val catalogIds = Providers.catalog.map { it.id }.toSet()
        assertTrue(Providers.bestSix.all { it in catalogIds })
    }

    @Test fun `featured and additional servers partition the catalog`() {
        val all = Providers.catalog.map { it.id }
        val featured = Providers.featured().map { it.id }
        val more = Providers.more().map { it.id }
        assertEquals(35, all.size)
        assertEquals(6, featured.size)
        assertEquals(0, featured.intersect(more.toSet()).size)
        assertEquals(all.toSet(), (featured + more).toSet())
        assertEquals(all.size, featured.size + more.size)
    }

    @Test fun `confirmed playback outranks an untried server and a recent failure is demoted`() {
        val stats = mapOf("vidlink" to ProviderStat(ok = 2, lastLatencyMs = 2000),
            "vidzee" to ProviderStat(ok = 5, consecutiveBad = 1, lastLatencyMs = 40))
        val order = Providers.ordered({ stats[it] ?: ProviderStat() }).map { it.id }
        assertEquals("vidlink", order.first())
        assertEquals("vidzee", order.last())
        assertEquals(Providers.defaultOrder.filter { it !in stats }, order.filter { it !in stats })
    }

    @Test fun `an untried server is preferred to one with a slow playback start`() {
        val stats = mapOf("vidlink" to ProviderStat(ok = 1, lastLatencyMs = 5_000),
            "vidzee" to ProviderStat(ok = 3, lastLatencyMs = 5_001))
        val order = Providers.ordered({ stats[it] ?: ProviderStat() }).map { it.id }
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
        assertFalse(Providers.catalog.any { "2embed.skin" in it.build(movie, 1, 1, 0) })
    }

    @Test fun `CineSrc is offered for every title after confirmed playback`() {
        val animeFilm = movie.copy(id = 129, title = "Spirited Away", genreIds = listOf(16), originalLanguage = "ja")
        val animeSeries = show.copy(genreIds = listOf(16), originalLanguage = "ja")
        assertEquals(35, Providers.catalog.size)
        assertEquals("cinesrc", Providers.defaultOrder.first())
        assertEquals("cinesrc", Providers.byId("cinesrc").id)
        assertEquals("cinesrc", Providers.ordered({ ProviderStat() }).first().id)
        for (item in listOf(movie, show, animeFilm, animeSeries)) {
            assertTrue(Providers.build("cinesrc", item, 1, 1, 0).startsWith("https://cinesrc.st/embed/"))
        }
    }

    @Test fun `CineSrc uses the tested movie and episode paths`() {
        val animeFilm = movie.copy(id = 129, genreIds = listOf(16), originalLanguage = "ja")
        assertEquals("https://cinesrc.st/embed/movie/129", Providers.build("cinesrc", animeFilm, 1, 1, 0))
        assertEquals("https://cinesrc.st/embed/movie/129?t=92&continueprompt=false", Providers.build("cinesrc", animeFilm, 1, 1, 92))
        assertEquals("https://cinesrc.st/embed/tv/1396?s=2&e=5&autonext=false", Providers.build("cinesrc", show, 2, 5, 0))
    }

    @Test fun `CineSrc yields to healthier choices on this device`() {
        val rank = Providers.ordered({ id ->
            when (id) {
                "cinesrc" -> ProviderStat(consecutiveBad = 1)
                "vixsrc" -> ProviderStat(ok = 1, lastLatencyMs = 2_700)
                else -> ProviderStat()
            }
        })
        assertEquals("vixsrc", rank.first().id)
        assertEquals("cinesrc", rank.last().id)
    }
}
