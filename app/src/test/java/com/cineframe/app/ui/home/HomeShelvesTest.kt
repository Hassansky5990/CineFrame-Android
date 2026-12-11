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
}
