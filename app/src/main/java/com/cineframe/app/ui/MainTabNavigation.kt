package com.cineframe.app.ui

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

internal enum class MainTab(val route: String, val label: String) {
    Discover("home", "Discover"), Search("search", "Search"), Library("library", "Library")
}

internal class MainTabNavigation(
    private val currentRoute: () -> String?,
    private val navigate: (MainTab) -> Unit,
) {
    // A repeat tap belongs to the visible screen. It must not fire again on Back or rotation.
    private val retaps = MainTab.entries.associateWith {
        MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    }

    fun retapsFor(tab: MainTab): SharedFlow<Unit> = retaps.getValue(tab)

    fun open(tab: MainTab) {
        if (currentRoute() == tab.route) retaps.getValue(tab).tryEmit(Unit) else navigate(tab)
    }
}
