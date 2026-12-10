package com.cineframe.app.ui.person

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cineframe.app.data.CatalogRepository
import com.cineframe.app.data.PersonDetail
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PersonState(
    val loading: Boolean = true,
    val error: String? = null,
    val person: PersonDetail? = null,
)

class PersonViewModel(
    private val catalog: CatalogRepository,
    private val personId: Int,
) : ViewModel() {

    private val _state = MutableStateFlow(PersonState())
    val state: StateFlow<PersonState> = _state

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val person = catalog.person(personId)
                _state.update { it.copy(loading = false, person = person) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message ?: "Couldn't load this person.") }
            }
        }
    }
}
