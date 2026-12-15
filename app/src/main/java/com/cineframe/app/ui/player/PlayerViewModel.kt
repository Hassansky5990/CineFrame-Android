package com.cineframe.app.ui.player

import android.os.SystemClock
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cineframe.app.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

@Immutable
data class PlayerState(
    val booting: Boolean = true, val error: String? = null, val item: MediaItem? = null,
    val title: String = "", val provider: String = "", val providerLabel: String = "",
    val url: String = "", val webLoading: Boolean = false, val attempt: Int = 0,
    val season: Int = 1, val episode: Int = 1, val seasons: List<Season> = emptyList(),
    val message: String? = null, val allFailed: Boolean = false, val waitingForNetwork: Boolean = false,
    val offerNext: Boolean = false, val diagnostics: List<ProbeResult> = emptyList(),
    val diagnosticsRunning: Boolean = false, val providerSheetOpen: Boolean = false,
    val ranking: List<String> = emptyList(), val speeds: Map<String, ProviderStat> = emptyMap(),
)

class PlayerViewModel(private val catalog: CatalogRepository, private val library: LibraryStore,
    private val settings: SettingsStore, private val mediaType: String, private val id: Int,
    startSeason: Int, startEpisode: Int, initiallyOnline: Boolean) : ViewModel() {
    private val _state = MutableStateFlow(PlayerState(season = startSeason.coerceAtLeast(1), episode = startEpisode.coerceAtLeast(1)))
    val state: StateFlow<PlayerState> = _state
    private val round = PlaybackRound()
    private var online = initiallyOnline
    private var watchdog: Job? = null
    private var checking: Job? = null
    private var starting: Job? = null
    private var messageJob: Job? = null
    private var ready = false
    private var confirmed = false
    private var attemptStarted = 0L
    private var lastSave = 0L
    private var position = 0
    private var duration = 0
    private var dirty = false

    init { if (online) bootstrap() else waitForConnection() }

    private fun bootstrap() {
        if (starting?.isActive == true) return
        _state.update { it.copy(booting = true, error = null, waitingForNetwork = false) }
        starting = viewModelScope.launch {
            try {
                val history = library.historyFor(id, mediaType)
                val detail = catalog.detail(history?.item ?: MediaItem(id, mediaType, ""))
                val s = state.value
                val same = history?.takeIf { it.season == s.season && it.episode == s.episode }
                position = same?.progressSeconds ?: 0
                duration = same?.durationSeconds ?: 0
                _state.update { it.copy(booting = false, item = detail.item, title = detail.item.title, seasons = detail.seasons) }
                library.recordHistory(detail.item, s.season, s.episode, position, duration, same?.episodeTitle)
                startServer(order().first(), fresh = true)
                if (same?.episodeTitle == null) fetchEpisodeName(s.season, s.episode)
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                if (!online) waitForConnection() else _state.update { it.copy(booting = false, error = e.message ?: "Couldn’t load the title.") }
            }
        }
    }

    private fun fetchEpisodeName(season: Int, episode: Int) {
        if (mediaType != "tv") return
        viewModelScope.launch {
            try { catalog.episodes(id, season).firstOrNull { it.number == episode }?.let {
                library.setEpisodeTitle(id, mediaType, season, episode, it.name)
            } } catch (e: CancellationException) { throw e } catch (_: Exception) { /* Playback does not require an episode name. */ }
        }
    }

    private fun order(): List<String> {
        val item = state.value.item ?: return Providers.defaultOrder
        val kind = PlaybackKind.forItem(item)
        return Providers.ordered { id -> library.stat(id, kind) }.map { it.id }
    }

    private fun startServer(server: String, fresh: Boolean = false) {
        val s = state.value
        val item = s.item ?: return
        val provider = Providers.catalog.firstOrNull { it.id == server } ?: return
        if (!online) { waitForConnection(); return }
        saveProgressNow()
        ready = false
        confirmed = false
        attemptStarted = SystemClock.elapsedRealtime()
        val attempt = round.start(server, fresh)
        _state.update { it.copy(attempt = attempt, provider = server, providerLabel = provider.label,
            url = Providers.build(server, item, s.season, s.episode, position), webLoading = true,
            offerNext = false, allFailed = false, error = null, waitingForNetwork = false) }
        watchdog?.cancel()
        watchdog = viewModelScope.launch { delay(18_000); fail(attempt, "didn’t respond") }
    }

    fun onPageFinished(attempt: Int) {
        if (!round.accepts(attempt) || !state.value.webLoading || state.value.waitingForNetwork) return
        _state.update { it.copy(webLoading = false) }
        watchdog?.cancel()
        // A cross-origin player can be working even when it doesn't expose a video heartbeat.
        if (!ready) watchdog = viewModelScope.launch {
            delay(15_000)
            if (round.accepts(attempt) && !ready) _state.update { it.copy(offerNext = true) }
        }
    }

    fun onWebError(attempt: Int) = fail(attempt, "couldn’t load")

    private fun fail(attempt: Int, reason: String, recordFailure: Boolean = true) {
        if (!round.accepts(attempt)) return
        if (!online) { waitForConnection(); return }
        if (!round.fail(attempt)) return
        watchdog?.cancel()
        val s = state.value
        if (recordFailure) s.item?.let { library.noteProvider(s.provider, PlaybackKind.forItem(it), ok = false) }
        val next = round.next(order())
        if (next == null) _state.update { it.copy(webLoading = false, allFailed = true, offerNext = false,
            error = "None of the servers could open this title. Try again later or choose a server.") }
        else {
            showMessage("${s.providerLabel} $reason. Trying ${Providers.byId(next).label}…")
            startServer(next)
        }
    }

    fun nextServer() = fail(state.value.attempt, "was skipped", recordFailure = false)

    fun switchProvider(server: String) {
        closeProviderSheet()
        if (!round.isActive(server)) startServer(server, fresh = true)
    }

    fun retry() {
        closeProviderSheet()
        if (!online) { waitForConnection(); return }
        val s = state.value
        if (s.item == null) bootstrap() else startServer(if (s.allFailed || s.provider.isBlank()) order().first() else s.provider, fresh = true)
    }

    fun setOnline(value: Boolean) {
        if (online == value) return
        online = value
        if (!value && !ready) waitForConnection()
        if (value && state.value.waitingForNetwork) retry()
    }

    private fun waitForConnection() {
        watchdog?.cancel()
        round.disconnect()
        _state.update { it.copy(waitingForNetwork = true, booting = false, webLoading = false, offerNext = false, error = null, allFailed = false) }
    }

    fun onHeartbeat(attempt: Int) {
        if (!round.accepts(attempt)) return
        ready = true
        watchdog?.cancel()
        _state.update { it.copy(offerNext = false, webLoading = false, waitingForNetwork = false) }
    }

    fun onProgress(attempt: Int, seconds: Int, length: Int) {
        if (!round.accepts(attempt) || seconds <= 0 || (length > 0 && seconds > length + 2L)) return
        if (seconds == position && length == duration) return
        position = seconds
        if (length > 0) duration = length
        dirty = true
        if (SystemClock.elapsedRealtime() - lastSave >= 24_000) saveProgressNow()
    }

    fun onPlaybackStarted(attempt: Int, confirmationMs: Int) {
        if (!round.accepts(attempt) || confirmed || confirmationMs !in 0..4_000) return
        val s = state.value
        val item = s.item ?: return
        val startupMs = SystemClock.elapsedRealtime() - attemptStarted - confirmationMs
        if (startupMs <= 0) return
        confirmed = true
        onHeartbeat(attempt)
        library.noteProvider(s.provider, PlaybackKind.forItem(item), ok = true, latencyMs = startupMs)
    }

    /**
     * The player page is destroyed while Server lab runs, so store the playhead
     * in the current URL. Returning from the lab then reloads near where the
     * viewer left off instead of restarting the film.
     */
    fun pauseForLab() {
        saveProgressNow()
        val s = state.value
        val item = s.item ?: return
        _state.update { it.copy(url = Providers.build(s.provider, item, s.season, s.episode, position)) }
    }

    fun saveProgressNow() {
        if (!dirty) return
        val s = state.value
        library.updateProgress(id, mediaType, s.season, s.episode, position, duration)
        dirty = false
        lastSave = SystemClock.elapsedRealtime()
    }

    private fun goToEpisode(season: Int, episode: Int) {
        saveProgressNow()
        checking?.cancel()
        position = 0; duration = 0
        _state.update { it.copy(season = season, episode = episode, diagnostics = emptyList(), diagnosticsRunning = false, providerSheetOpen = false) }
        state.value.item?.let { library.recordHistory(it, season, episode) }
        startServer(state.value.provider, fresh = true)
        fetchEpisodeName(season, episode)
    }

    private fun next(): Pair<Int, Int>? {
        val s = state.value
        if (s.episode < (s.seasons.find { it.number == s.season }?.episodeCount ?: 0)) return s.season to s.episode + 1
        return s.seasons.firstOrNull { it.number > s.season && it.episodeCount > 0 }?.let { it.number to 1 }
    }

    fun nextEpisode() { next()?.let { goToEpisode(it.first, it.second) } ?: showMessage("That was the last episode.") }
    fun previousEpisode() {
        val s = state.value
        if (s.episode > 1) goToEpisode(s.season, s.episode - 1)
        else s.seasons.lastOrNull { it.number < s.season && it.episodeCount > 0 }?.let { goToEpisode(it.number, it.episodeCount) }
            ?: showMessage("You’re at the first episode.")
    }

    fun onPlaybackEnded(attempt: Int) {
        if (!round.accepts(attempt)) return
        saveProgressNow()
        if (state.value.item?.isTv != true) return
        if (settings.autoplayNext && next() != null) nextEpisode() else showMessage("Episode finished.")
    }

    fun openProviderSheet() {
        val ordered = order()
        val kind = state.value.item?.let { PlaybackKind.forItem(it) }
        val speeds = if (kind == null) emptyMap() else Providers.catalog.associate { it.id to library.stat(it.id, kind) }
        _state.update { it.copy(providerSheetOpen = true, ranking = ordered, speeds = speeds) }
    }

    fun closeProviderSheet() = _state.update { it.copy(providerSheetOpen = false) }

    fun runDiagnostics() {
        val s = state.value
        val item = s.item ?: return
        if (s.diagnosticsRunning || !online) return
        _state.update { it.copy(diagnosticsRunning = true, diagnostics = emptyList()) }
        checking = viewModelScope.launch {
            val limit = Semaphore(3)
            coroutineScope { Providers.catalog.forEach { server -> launch {
                val check = limit.withPermit { Providers.probe(server, item, s.season, s.episode) }
                _state.update { it.copy(diagnostics = it.diagnostics + check) }
            } } }
            _state.update { it.copy(diagnosticsRunning = false) }
        }
    }

    private fun showMessage(text: String) {
        _state.update { it.copy(message = text) }
        messageJob?.cancel()
        messageJob = viewModelScope.launch { delay(4_000); _state.update { it.copy(message = null) } }
    }

    override fun onCleared() { saveProgressNow(); super.onCleared() }
}
