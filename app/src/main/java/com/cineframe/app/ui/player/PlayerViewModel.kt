package com.cineframe.app.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cineframe.app.data.CatalogRepository
import com.cineframe.app.data.LibraryStore
import com.cineframe.app.data.MediaItem
import com.cineframe.app.data.ProbeResult
import com.cineframe.app.data.Providers
import com.cineframe.app.data.Season
import com.cineframe.app.data.SettingsStore
import com.cineframe.app.data.StreamProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlayerState(
    val booting: Boolean = true,
    val error: String? = null,
    val item: MediaItem? = null,
    val title: String = "",
    val provider: String = "vidzee",
    val providerLabel: String = "VidZee",
    val url: String = "",
    val webLoading: Boolean = true,
    val reloadToken: Int = 0,
    val season: Int = 1,
    val episode: Int = 1,
    val seasons: List<Season> = emptyList(),
    val overlayVisible: Boolean = true,
    val message: String? = null,
    val allFailed: Boolean = false,
    val diagnostics: List<ProbeResult>? = null,
    val diagnosticsRunning: Boolean = false,
    val providerSheetOpen: Boolean = false,
    val resumeSeconds: Int = 0,
)

class PlayerViewModel(
    private val catalog: CatalogRepository,
    private val library: LibraryStore,
    private val settings: SettingsStore,
    private val mediaType: String,
    private val id: Int,
    startSeason: Int,
    startEpisode: Int,
) : ViewModel() {

    private val _state = MutableStateFlow(
        PlayerState(season = startSeason.coerceAtLeast(1), episode = startEpisode.coerceAtLeast(1))
    )
    val state: StateFlow<PlayerState> = _state

    private val tried = linkedSetOf<String>()
    private var watchdog: Job? = null
    private var lastProgress = 0
    private var lastDuration = 0
    private var messageJob: Job? = null

    init {
        bootstrap()
    }

    private fun bootstrap() = viewModelScope.launch {
        try {
            val detail = catalog.detail(MediaItem(id = id, mediaType = mediaType, title = ""))
            val history = library.historyFor(id, mediaType)
            val s = _state.value
            val resume = if (history != null && history.season == s.season && history.episode == s.episode) {
                history.progressSeconds
            } else 0
            _state.update {
                it.copy(
                    booting = false,
                    item = detail.item,
                    title = detail.item.title,
                    seasons = detail.seasons,
                    resumeSeconds = resume,
                )
            }
            val sameEpisode = history != null && history.season == s.season && history.episode == s.episode
            var epTitle: String? = if (sameEpisode) history?.episodeTitle else null
            if (mediaType == "tv" && epTitle == null) {
                epTitle = runCatching { catalog.episodes(id, s.season) }.getOrNull()
                    ?.firstOrNull { it.number == s.episode }?.name
            }
            library.recordHistory(
                detail.item,
                s.season,
                s.episode,
                resume,
                if (sameEpisode) history?.durationSeconds ?: 0 else 0,
                epTitle,
            )
            launchProvider(bestProvider())
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(booting = false, error = e.message ?: "Couldn't open the player.") }
        }
    }

    private fun bestProvider(): String =
        Providers.ordered { library.stat(it) }
            .firstOrNull { library.stat(it.id).consecutiveBad < 2 }
            ?.id
            ?: Providers.defaultOrder.first()

    private fun launchProvider(providerId: String) {
        val item = _state.value.item ?: return
        val s = _state.value
        providerConfirmed = false
        heartbeatSeen = false
        val effectiveResume = maxOf(s.resumeSeconds, lastProgress)
        val url = Providers.build(providerId, item, s.season, s.episode, effectiveResume)
        _state.update {
            it.copy(
                provider = providerId,
                providerLabel = Providers.byId(providerId).label,
                url = url,
                webLoading = true,
                allFailed = false,
                error = null,
            )
        }
        armWatchdog()
    }

    private fun armWatchdog(delayMs: Long = 18_000) {
        watchdog?.cancel()
        watchdog = viewModelScope.launch {
            delay(delayMs)
            if (!providerConfirmed && !heartbeatSeen) {
                onProviderFailed("timed out")
            }
        }
    }

    fun onPageStarted() {
        _state.update { it.copy(webLoading = true) }
    }

    fun onPageFinished() {
        _state.update { it.copy(webLoading = false) }
        if (providerConfirmed || heartbeatSeen) {
            watchdog?.cancel()
        } else {
            // Page shell loaded but no video progress yet: keep a watchdog
            // armed so a blank/stalled embed still fails over.
            armWatchdog(20_000)
        }
    }

    fun onWebError() {
        if (_state.value.url.isNotBlank()) onProviderFailed("couldn't load")
    }

    private fun onProviderFailed(reason: String) {
        watchdog?.cancel()
        val current = _state.value.provider
        tried.add(current)
        library.noteProvider(current, ok = false)
        val ranked = Providers.ordered { library.stat(it) }
        val next = ranked.firstOrNull { it.id !in tried }
        if (next == null) {
            _state.update {
                it.copy(webLoading = false, allFailed = true, error = "Every server failed to load. That usually means the title isn't on the embed services, or your connection is blocking them.")
            }
            return
        }
        showMessage("${Providers.byId(current).label} $reason. Trying ${next.label}…")
        launchProvider(next.id)
    }

    fun switchProvider(providerId: String) {
        tried.clear()
        _state.update { it.copy(providerSheetOpen = false) }
        launchProvider(providerId)
    }

    fun retry() {
        tried.clear()
        _state.update { it.copy(reloadToken = it.reloadToken + 1, webLoading = true, allFailed = false, error = null) }
        armWatchdog()
    }

    fun reloadCurrent() {
        _state.update { it.copy(reloadToken = it.reloadToken + 1, webLoading = true, allFailed = false) }
        armWatchdog()
    }

    fun openProviderSheet() = _state.update { it.copy(providerSheetOpen = true, overlayVisible = true, diagnostics = it.diagnostics) }
    fun closeProviderSheet() = _state.update { it.copy(providerSheetOpen = false) }

    fun toggleOverlay() = _state.update { it.copy(overlayVisible = !it.overlayVisible) }
    fun showOverlay() = _state.update { it.copy(overlayVisible = true) }

    fun onProgress(seconds: Int, duration: Int) {
        if (seconds <= 0) return
        watchdog?.cancel()
        lastProgress = seconds
        if (duration > 0) lastDuration = duration
        library.updateProgress(id, mediaType, _state.value.season, _state.value.episode, seconds, duration)
        val s = _state.value
        if (!providerConfirmed) {
            providerConfirmed = true
            library.noteProvider(s.provider, ok = true)
        }
    }

    private var providerConfirmed = false
    private var heartbeatSeen = false

    /** Page reports a real <video> element became ready (may still be paused awaiting a tap). */
    fun onHeartbeat() {
        heartbeatSeen = true
        watchdog?.cancel()
    }

    fun saveProgressNow() {
        if (lastProgress > 0) {
            library.updateProgress(id, mediaType, _state.value.season, _state.value.episode, lastProgress, lastDuration)
            lastProgress = 0
        }
    }

    fun goToEpisode(season: Int, episode: Int) {
        saveProgressNow()
        providerConfirmed = false
        tried.clear()
        _state.update { it.copy(season = season, episode = episode, resumeSeconds = 0) }
        _state.value.item?.let { library.recordHistory(it, season, episode) }
        if (mediaType == "tv") {
            viewModelScope.launch {
                runCatching { catalog.episodes(id, season) }.getOrNull()
                    ?.firstOrNull { it.number == episode }?.name
                    ?.let { title -> library.setEpisodeTitle(id, mediaType, season, episode, title) }
            }
        }
        launchProvider(_state.value.provider)
    }

    fun nextEpisode() {
        val s = _state.value
        val season = s.seasons.firstOrNull { it.number == s.season }
        if (season != null && s.episode < season.episodeCount) {
            goToEpisode(s.season, s.episode + 1)
        } else {
            val next = s.seasons.firstOrNull { it.number > s.season && it.episodeCount > 0 }
            if (next != null) goToEpisode(next.number, 1) else showMessage("That was the last episode.")
        }
    }

    fun previousEpisode() {
        val s = _state.value
        if (s.episode > 1) {
            goToEpisode(s.season, s.episode - 1)
        } else {
            val previous = s.seasons.lastOrNull { it.number < s.season && it.episodeCount > 0 }
            if (previous != null) goToEpisode(previous.number, previous.episodeCount) else showMessage("You're at the first episode.")
        }
    }

    /** Called from the page when the video fires its `ended` event. */
    fun onPlaybackEnded() {
        if (!_state.value.seasons.isNotEmpty()) return
        if (settings.autoplayNext && hasNextEpisode()) {
            nextEpisode()
        } else {
            showMessage("Episode finished.")
        }
    }

    private fun hasNextEpisode(): Boolean {
        val s = _state.value
        val season = s.seasons.firstOrNull { it.number == s.season } ?: return false
        return s.episode < season.episodeCount || s.seasons.any { it.number > s.season && it.episodeCount > 0 }
    }

    fun runDiagnostics() {
        val item = _state.value.item ?: return
        if (_state.value.diagnosticsRunning) return
        _state.update { it.copy(diagnosticsRunning = true, diagnostics = emptyList()) }
        viewModelScope.launch {
            val s = _state.value
            val results = coroutineScope {
                Providers.allProviders().map { provider ->
                    async { Providers.probe(provider, item, s.season, s.episode) }
                }.awaitAll()
            }
            results.forEach { r ->
                if (r.reachable) library.noteProvider(r.provider, ok = true, latencyMs = r.latencyMs)
                else library.noteProvider(r.provider, ok = false)
            }
            _state.update {
                it.copy(
                    diagnosticsRunning = false,
                    diagnostics = results.sortedWith(
                        compareByDescending<ProbeResult> { r -> r.reachable }.thenBy { r -> r.latencyMs }
                    ),
                )
            }
        }
    }

    fun dismissMessage() = _state.update { it.copy(message = null) }

    private fun showMessage(text: String) {
        _state.update { it.copy(message = text) }
        messageJob?.cancel()
        messageJob = viewModelScope.launch {
            delay(4_000)
            _state.update { if (it.message == text) it.copy(message = null) else it }
        }
    }
}
