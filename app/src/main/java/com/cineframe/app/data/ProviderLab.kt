package com.cineframe.app.data

/**
 * The four groups a viewer can pick from the home screen. Each one is tested
 * with the same title used by the December browser benchmark so device
 * results stay comparable with the published measurements.
 */
internal enum class LabCategory(
    val key: String,
    val label: String,
    val kind: PlaybackKind,
    val item: MediaItem,
    val season: Int,
    val episode: Int,
) {
    Film(
        key = "film",
        label = "Films",
        kind = PlaybackKind.Movie,
        item = MediaItem(id = 157336, mediaType = "movie", title = "Interstellar"),
        season = 1,
        episode = 1,
    ),
    Series(
        key = "series",
        label = "Series",
        kind = PlaybackKind.Series,
        item = MediaItem(id = 1396, mediaType = "tv", title = "Breaking Bad"),
        season = 1,
        episode = 1,
    ),
    AnimeSeries(
        key = "anime-series",
        label = "Anime series",
        kind = PlaybackKind.AnimatedSeries,
        item = MediaItem(id = 1429, mediaType = "tv", title = "Attack on Titan", genreIds = listOf(16)),
        season = 1,
        episode = 1,
    ),
    AnimeFilm(
        key = "anime-film",
        label = "Anime films",
        kind = PlaybackKind.AnimatedMovie,
        item = MediaItem(id = 129, mediaType = "movie", title = "Spirited Away", genreIds = listOf(16)),
        season = 1,
        episode = 1,
    );

    companion object {
        fun byKey(key: String): LabCategory? = entries.firstOrNull { it.key == key }
    }
}

/** Quick checks the top servers currently ranked for the target track; full checks every applicable server. */
internal enum class LabScope(val key: String, val label: String) {
    Quick("quick", "Quick"),
    Full("full", "Full");

    companion object {
        fun byKey(key: String): LabScope = entries.firstOrNull { it.key == key } ?: Full
    }
}

/**
 * One title to measure. Category targets are saved as reports; a target built
 * from the player is an ad-hoc check that still updates provider health.
 */
internal data class LabTarget(
    val key: String,
    val label: String,
    val item: MediaItem,
    val season: Int,
    val episode: Int,
    val kind: PlaybackKind,
    val category: LabCategory? = null,
    val audio: AudioTrack = AudioTrack.Original,
) {
    companion object {
        fun of(category: LabCategory): LabTarget = LabTarget(
            key = category.key,
            label = category.label,
            item = category.item,
            season = category.season,
            episode = category.episode,
            kind = category.kind,
            category = category,
        )

        fun title(item: MediaItem, season: Int, episode: Int, audio: AudioTrack = AudioTrack.Original): LabTarget = LabTarget(
            key = "title:${item.mediaType}:${item.id}:${audio.key}",
            label = item.title,
            item = item,
            season = season.coerceAtLeast(1),
            episode = episode.coerceAtLeast(1),
            kind = PlaybackKind.forItem(item),
            audio = audio,
        )
    }
}

/**
 * Outcome keys are stored as stable strings instead of enum names, so release
 * builds keep reading reports written by debug builds.
 */
internal enum class LabOutcome(val confirmed: Boolean, val key: String) {
    Fast(true, "fast"),
    Slow(true, "slow"),
    NoPlayback(false, "no-playback"),
    Unreachable(false, "unreachable");

    companion object {
        fun byKey(key: String): LabOutcome? = entries.firstOrNull { it.key == key }
    }
}

internal data class LabResult(
    val provider: String,
    val outcome: LabOutcome,
    val latencyMs: Long = 0,
)

/** A ranked set of results that is shown but not saved as a category report. */
internal data class LabBoard(
    val key: String,
    val label: String,
    val checkedAt: Long,
    val results: List<LabResult>,
) {
    fun ranked(): List<LabResult> = rankLabResults(results)
    fun fastest(): LabResult? = ranked().firstOrNull { it.outcome.confirmed }
}

internal fun rankLabResults(results: List<LabResult>): List<LabResult> = results.sortedWith(
    compareBy<LabResult> { it.outcome.ordinal }
        .thenBy { it.latencyMs.takeIf { ms -> ms > 0 } ?: Long.MAX_VALUE }
        .thenBy { Providers.defaultOrder.indexOf(it.provider).takeIf { i -> i >= 0 } ?: Int.MAX_VALUE }
)

internal data class LabReport(
    val category: LabCategory,
    val checkedAt: Long,
    val results: List<LabResult>,
    val scope: LabScope = LabScope.Full,
) {
    fun ranked(): List<LabResult> = rankLabResults(results)

    fun fastest(): LabResult? = ranked().firstOrNull { it.outcome.confirmed }

    fun resultFor(provider: String): LabResult? = results.firstOrNull { it.provider == provider }

    val fastCount: Int get() = results.count { it.outcome == LabOutcome.Fast }
    val slowCount: Int get() = results.count { it.outcome == LabOutcome.Slow }
    val failedCount: Int get() = results.count { !it.outcome.confirmed }
}

internal data class LabProbe(val provider: StreamProvider, val url: String)

internal object ProviderLab {
    const val FAST_MS = 5_000L
    const val SLOW_MS = 12_000L
    const val TIMEOUT_MS = SLOW_MS
    const val QUICK_COUNT = 6

    /** A confirmed playback start at or below five seconds is fast, twelve is the cutoff. */
    fun classify(startupMs: Long): LabOutcome = when {
        startupMs <= 0 -> LabOutcome.NoPlayback
        startupMs <= FAST_MS -> LabOutcome.Fast
        startupMs <= SLOW_MS -> LabOutcome.Slow
        else -> LabOutcome.NoPlayback
    }

    /** The quick run measures the top servers currently ranked first for this target track. */
    fun quickProviders(library: LibraryStore, target: LabTarget): List<StreamProvider> =
        quickProvidersFor(target) { id -> library.stat(id, target.kind, target.audio) }

    internal fun quickProvidersFor(target: LabTarget, stat: (String) -> ProviderStat): List<StreamProvider> =
        Providers.ordered(stat, target.audio)
            .filter { it.appliesTo(target.item) }
            .take(QUICK_COUNT)

    /** Build every applicable route for one target, in the given order. Dub runs skip single-track servers. */
    fun plan(target: LabTarget, providers: List<StreamProvider> = Providers.catalog): List<LabProbe> =
        providers
            .filter { it.appliesTo(target.item) && (target.audio == AudioTrack.Original || it.supportsAudio) }
            .map { provider ->
                LabProbe(provider, Providers.build(provider.id, target.item, target.season, target.episode, 0, target.audio))
            }

    /** Every applicable catalog route is tested for a category, in the player's fallback order. */
    fun plan(category: LabCategory): List<LabProbe> = plan(LabTarget.of(category))

    /**
     * Applied only after a complete run. Fast and slow results count as a
     * confirmed playback with its measured start time; anything else demotes
     * the provider in the player's fallback order for the target's track.
     */
    fun apply(target: LabTarget, results: List<LabResult>, library: LibraryStore) {
        library.applyLabResults(target.kind, target.audio, results)
    }

    fun apply(report: LabReport, library: LibraryStore, audio: AudioTrack = AudioTrack.Original) {
        library.applyLabResults(report.category.kind, audio, report.results)
    }

    fun formatLatency(latencyMs: Long): String {
        val tenths = (latencyMs.coerceAtLeast(0) + 50) / 100
        return "${tenths / 10}.${tenths % 10} s"
    }
}
