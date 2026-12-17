package com.cineframe.app.ui.home

import com.cineframe.app.data.MediaItem
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class HomeShelvesTest {
    @Test fun `first useful shelf arrives while another is pending and a third has failed`() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val published = CompletableDeferred<Unit>()
        val routes = mutableListOf<String>()
        val errors = mutableListOf<String?>()
        val film = MediaItem(5, "movie", "A film")
        val job = launch {
            loadShelves(mapOf("slow" to { gate.await(); listOf(film) }, "failed" to { error("unavailable") }, "fast" to { listOf(film) }),
                onShelf = { name, _ -> routes.add(name); published.complete(Unit) }, onError = { errors.add(it.message) })
        }
        withTimeout(2000) { published.await() }
        assertEquals(listOf("fast"), routes)
        assertTrue(job.isActive)
        gate.complete(Unit); job.join()
        assertEquals(listOf("fast", "slow"), routes)
        assertEquals(listOf("unavailable"), errors)
    }

    @Test fun `first real shelf supplies featured art while for you never does`() {
        val plain = MediaItem(1, "movie", "Plain")
        val art1 = MediaItem(2, "movie", "Art one", backdropPath = "/one.jpg")
        val art2 = MediaItem(3, "tv", "Art two", backdropPath = "/two.jpg")
        assertTrue(pickCover(emptyList(), "foryou", listOf(art1)).isEmpty())
        assertEquals(listOf(art1, art2), pickCover(emptyList(), "movie", listOf(plain, art1, art2)))
        val existing = listOf(plain)
        assertEquals(existing, pickCover(existing, "trending", listOf(art1)))
        val plainOnly = (1..6).map { plain.copy(id = it) }
        assertEquals(plainOnly.take(5), pickCover(emptyList(), "tv", plainOnly))
    }
}
