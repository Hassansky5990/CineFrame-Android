package com.cineframe.app.ui.player

import org.junit.Assert.*
import org.junit.Test

class PlaybackRoundTest {
    @Test fun `late errors and heartbeats from a replaced page cannot affect the next attempt`() {
        val round = PlaybackRound()
        val first = round.start("one")
        assertTrue(round.fail(first))
        val second = round.start("two")
        assertFalse(round.accepts(first))
        assertFalse(round.fail(first))
        assertTrue(round.accepts(second))
        assertTrue(round.fail(second))
        assertFalse(round.fail(second))
        assertNull(round.next(listOf("two", "one")))
    }

    @Test fun `a manual retry on the same server gets a new identity and reopens the ladder`() {
        val round = PlaybackRound()
        round.fail(round.start("one"))
        val previous = round.start("two")
        val retry = round.start("two", fresh = true)
        assertFalse(round.fail(previous))
        assertTrue(round.fail(retry))
        assertEquals("one", round.next(listOf("two", "one")))
    }

    @Test fun `losing the network retires callbacks without blacklisting a server`() {
        val round = PlaybackRound()
        val old = round.start("one")
        round.disconnect()
        assertFalse(round.fail(old))
        assertEquals("one", round.next(listOf("one", "two")))
    }

    @Test fun `the picker can distinguish a working server from its retired attempts`() {
        val round = PlaybackRound()
        val first = round.start("one")
        assertTrue(round.isActive("one"))
        assertFalse(round.isActive("two"))
        assertTrue(round.fail(first))
        assertFalse(round.isActive("one"))

        val retry = round.start("one", fresh = true)
        assertFalse(round.fail(first))
        assertTrue(round.isActive("one"))
        assertTrue(round.accepts(retry))
        round.disconnect()
        assertFalse(round.isActive("one"))
    }
}
