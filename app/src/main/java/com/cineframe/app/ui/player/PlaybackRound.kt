package com.cineframe.app.ui.player

/** A late callback belongs to the WebView that emitted it, even on a same-server retry. */
internal class PlaybackRound {
    private val failed = mutableSetOf<String>()
    var attempt = 0
        private set
    private var active: String? = null

    fun start(server: String, fresh: Boolean = false): Int {
        if (fresh) failed.clear()
        active = server
        return ++attempt
    }

    fun accepts(id: Int) = id == attempt && active != null

    fun isActive(server: String) = active == server

    fun disconnect() { active = null }

    fun fail(id: Int): Boolean {
        if (!accepts(id)) return false
        failed += active!!
        active = null
        return true
    }

    fun next(order: List<String>) = order.firstOrNull { it !in failed }
}
