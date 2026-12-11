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
}
