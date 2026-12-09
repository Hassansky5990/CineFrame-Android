package com.cineframe.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import com.cineframe.app.AppContainer

/**
 * Lets every screen ask for its ViewModel without a DI graph:
 * viewModel(factory = viewModelFactory { MyViewModel(container) })
 */
inline fun <reified VM : ViewModel> viewModelFactory(
    crossinline create: (AppContainer) -> VM,
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        val app = extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as com.cineframe.app.CineFrameApplication
        return create(app.container) as T
    }
}
