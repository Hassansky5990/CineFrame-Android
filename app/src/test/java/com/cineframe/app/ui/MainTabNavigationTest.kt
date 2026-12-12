package com.cineframe.app.ui

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

class MainTabNavigationTest {
    @Test fun `switching tabs navigates but a repeat tap only reaches the active destination`() = runBlocking {
        var active = MainTab.Library
        val visits = mutableListOf<MainTab>()
        val taps = mutableListOf<MainTab>()
        val tabs = MainTabNavigation({ active.route }) { target -> active = target; visits += target }
        val collectors = MainTab.entries.map { tab ->
            launch(start = CoroutineStart.UNDISPATCHED) { tabs.retapsFor(tab).collect { taps += tab } }
        }
        try {
            tabs.open(MainTab.Search) // Library's empty-state shortcut
            yield()
            assertEquals(emptyList<MainTab>(), taps)
            MainTab.entries.forEach { tab ->
                tabs.open(tab)
                tabs.open(tab)
                yield()
            }
            assertEquals(listOf(MainTab.Search, MainTab.Discover, MainTab.Search, MainTab.Library), visits)
            assertEquals(MainTab.entries.toList(), taps)
        } finally {
            collectors.forEach { it.cancelAndJoin() }
        }
    }

    @Test fun `returning to Search does not reopen the keyboard from an old tap`() = runBlocking {
        var active = MainTab.Search
        val tabs = MainTabNavigation({ active.route }) { active = it }
        tabs.open(MainTab.Search)
        tabs.open(MainTab.Library)
        tabs.open(MainTab.Search)
        var focusRequests = 0
        val collector = launch(start = CoroutineStart.UNDISPATCHED) { tabs.retapsFor(MainTab.Search).collect { focusRequests++ } }
        try {
            yield()
            assertEquals(0, focusRequests)
            tabs.open(MainTab.Search)
            yield()
            assertEquals(1, focusRequests)
        } finally {
            collector.cancelAndJoin()
        }
    }
}
