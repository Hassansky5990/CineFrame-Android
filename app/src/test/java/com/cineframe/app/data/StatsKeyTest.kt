package com.cineframe.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class StatsKeyTest {

    @Test
    fun `stats are scoped per audio track`() {
        assertEquals("movie:original:vixsrc", statsKey(PlaybackKind.Movie, AudioTrack.Original, "vixsrc"))
        assertEquals(
            "animation-series:dub:aniflow",
            statsKey(PlaybackKind.AnimatedSeries, AudioTrack.EnglishDub, "aniflow"),
        )
    }

    @Test
    fun `legacy keys migrate to the original track`() {
        assertEquals("series:original:vidsrcsh", migrateStatsKey("series:vidsrcsh"))
        assertEquals("animation-movie:original:aniflow", migrateStatsKey("animation-movie:aniflow"))
    }

    @Test
    fun `current and unknown keys are left alone`() {
        assertEquals("movie:dub:aniflow", migrateStatsKey("movie:dub:aniflow"))
        assertEquals("something:else", migrateStatsKey("something:else"))
    }
}
