package com.cineframe.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cineframe.app.data.Backup
import com.cineframe.app.data.LabStore
import com.cineframe.app.data.LibraryStore
import com.cineframe.app.data.SettingsStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsState(
    val apiKey: String = "",
    val hasKey: Boolean = false,
    val apiBaseUrl: String = "",
    val dataSaver: Boolean = false,
    val autoplayNext: Boolean = true,
    val watchlistCount: Int = 0,
    val historyCount: Int = 0,
    val advancedOpen: Boolean = false,
    val savedFlash: Boolean = false,
    val backupMessage: String? = null,
)

class SettingsViewModel(
    private val settings: SettingsStore,
    private val library: LibraryStore,
    private val lab: LabStore,
) : ViewModel() {

    private val _state = MutableStateFlow(
        SettingsState(
            apiKey = settings.apiKey,
            hasKey = settings.apiKey.isNotBlank(),
            apiBaseUrl = settings.apiBaseUrl,
            dataSaver = settings.dataSaver,
            autoplayNext = settings.autoplayNext,
            watchlistCount = library.watchlist.value.size,
            historyCount = library.history.value.size,
        )
    )
    val state: StateFlow<SettingsState> = _state

    init {
        viewModelScope.launch {
            library.watchlist.collect { list -> _state.update { it.copy(watchlistCount = list.size) } }
        }
        viewModelScope.launch {
            library.history.collect { list -> _state.update { it.copy(historyCount = list.size) } }
        }
    }

    fun onApiKeyChange(value: String) = _state.update { it.copy(apiKey = value) }
    fun onBaseUrlChange(value: String) = _state.update { it.copy(apiBaseUrl = value) }

    fun saveApiKey() {
        settings.apiKey = _state.value.apiKey
        _state.update { it.copy(savedFlash = true, hasKey = settings.apiKey.isNotBlank()) }
        viewModelScope.launch {
            kotlinx.coroutines.delay(1_500)
            _state.update { it.copy(savedFlash = false) }
        }
    }

    fun saveBaseUrl() {
        settings.apiBaseUrl = _state.value.apiBaseUrl
        _state.update { it.copy(savedFlash = true) }
        viewModelScope.launch {
            kotlinx.coroutines.delay(1_500)
            _state.update { it.copy(savedFlash = false) }
        }
    }

    fun toggleAdvanced() = _state.update { it.copy(advancedOpen = !it.advancedOpen) }

    fun setDataSaver(value: Boolean) {
        settings.dataSaver = value
        _state.update { it.copy(dataSaver = value) }
    }

    fun setAutoplayNext(value: Boolean) {
        settings.autoplayNext = value
        _state.update { it.copy(autoplayNext = value) }
    }

    fun clearLibrary() {
        library.clearAll()
        lab.clear()
        _state.update { it.copy(watchlistCount = 0, historyCount = 0) }
    }

    // ---- Backup ----

    fun exportBackup(): String = Backup.encode(library, settings, lab)

    fun restoreBackup(text: String) {
        val restored = Backup.decode(text, library, settings, lab)
        showBackupMessage(if (restored) "Library restored." else "That file isn’t a CineFrame backup.")
    }

    fun backupSaved() = showBackupMessage("Backup saved.")

    fun backupFailed() = showBackupMessage("Couldn’t read or write that file.")

    private var backupMessageJob: Job? = null

    private fun showBackupMessage(text: String) {
        _state.update { it.copy(backupMessage = text) }
        backupMessageJob?.cancel()
        backupMessageJob = viewModelScope.launch {
            kotlinx.coroutines.delay(4_000)
            _state.update { it.copy(backupMessage = null) }
        }
    }
}
