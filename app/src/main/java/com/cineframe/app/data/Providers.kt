package com.cineframe.app.data

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ProbeResult(val provider: String, val reachable: Boolean, val latencyMs: Long, val status: Int?)

internal enum class PlaybackKind(val storageKey: String) {
    Movie("movie"), Series("series"), AnimatedMovie("animation-movie"), AnimatedSeries("animation-series");

    companion object {
        fun forItem(item: MediaItem): PlaybackKind = when {
            16 in item.genreIds -> if (item.isTv) AnimatedSeries else AnimatedMovie
            item.isTv -> Series
            else -> Movie
        }
    }
}

/**
 * The stream ladder. Every provider takes a TMDB id, so no scraping or
 * resolving happens on the device - the embed service owns playback. The
 * ladder exists because these domains come and go; when one stops answering
 * the player moves to the next.
 */
data class StreamProvider(
    val id: String,
    val label: String,
    val supportsResume: Boolean = false,
    val build: (item: MediaItem, season: Int, episode: Int, resumeSeconds: Int) -> String,
)

object Providers {

    private val all: List<StreamProvider> = listOf(
        StreamProvider("vidzee", "VidZee") { item, s, e, _ ->
            if (item.isTv) "https://player.vidzee.wtf/embed/tv/${item.id}/$s/$e"
            else "https://player.vidzee.wtf/embed/movie/${item.id}"
        },
        StreamProvider("vixsrc", "VixSrc") { item, s, e, _ ->
            if (item.isTv) "https://vixsrc.to/tv/${item.id}/$s/$e"
            else "https://vixsrc.to/movie/${item.id}"
        },
        StreamProvider("vidlink", "VidLink", supportsResume = true) { item, s, e, resume ->
            val base = if (item.isTv) "https://vidlink.pro/tv/${item.id}/$s/$e"
            else "https://vidlink.pro/movie/${item.id}"
            buildUrl(base) {
                if (resume > 15) append("startAt", "$resume")
                append("autoplay", "true")
            }
        },
        StreamProvider("vidnest", "VidNest", supportsResume = true) { item, s, e, resume ->
            val base = if (item.isTv) "https://vidnest.fun/tv/${item.id}/$s/$e"
            else "https://vidnest.fun/movie/${item.id}"
            buildUrl(base) { if (resume > 15) append("startAt", "$resume") }
        },
        StreamProvider("vidsrcto", "VidSrc") { item, s, e, _ ->
            if (item.isTv) "https://vidsrc.to/embed/tv/${item.id}/$s/$e"
            else "https://vidsrc.to/embed/movie/${item.id}"
        },
        StreamProvider("vidsrcsu", "VidSrc.su") { item, s, e, _ ->
            if (item.isTv) "https://vidsrc.su/embed/tv/${item.id}/$s/$e"
            else "https://vidsrc.su/embed/movie/${item.id}"
        },
        StreamProvider("vidfast", "VidFast", supportsResume = true) { item, s, e, resume ->
            val base = if (item.isTv) "https://vidfast.vc/tv/${item.id}/$s/$e"
            else "https://vidfast.vc/movie/${item.id}"
            buildUrl(base) {
                if (resume > 15) append("startAt", "$resume")
                append("autoPlay", "true")
            }
        },
        StreamProvider("embedheaven", "EmbedHeaven") { item, s, e, _ ->
            val base = if (item.isTv) "https://player.embedheaven.st/tv/${item.id}/$s/$e"
            else "https://player.embedheaven.st/movie/${item.id}"
            buildUrl(base) {
                append("autoplay", "1")
                append("color", "E50914")
                append("showServersTab", "0")
                if (item.isTv) append("nextEpisode", "1")
            }
        },
        StreamProvider("2embedcc", "2Embed.cc") { item, s, e, _ ->
            if (item.isTv) "https://www.2embed.cc/embedtv/${item.id}&s=$s&e=$e"
            else "https://www.2embed.cc/embed/${item.id}"
        },
        StreamProvider("vidrift", "VidRift") { item, s, e, _ ->
            val base = if (item.isTv) "https://embed.vidrift.net/embed/tv/${item.id}/$s/$e"
            else "https://embed.vidrift.net/embed/movie/${item.id}"
            buildUrl(base) {
                append("title", item.title)
                append("brand", "CineFrame")
                append("brandColor", "e50914")
                append("fs", "parent")
                append("hide", "progress,play,volume,time,fullscreen")
            }
        },
        StreamProvider("multiembed", "MultiEmbed") { item, s, e, _ ->
            if (item.isTv) "https://multiembed.mov/?video_id=${item.id}&tmdb=1&s=$s&e=$e"
            else "https://multiembed.mov/?video_id=${item.id}&tmdb=1"
        },
    )

    val defaultOrder: List<String> = all.map { it.id }

    private val cineSrc = StreamProvider("cinesrc", "CineSrc", supportsResume = true) { item, _, _, resume ->
        buildUrl("https://cinesrc.st/embed/movie/${item.id}") {
            if (resume > 15) {
                append("t", "$resume")
                append("continueprompt", "false")
            }
        }
    }
    private val withCineSrc = listOf(cineSrc) + all

    fun byId(id: String, item: MediaItem? = null): StreamProvider =
        allProviders(item).let { choices -> choices.firstOrNull { it.id == id } ?: all.first() }

    fun allProviders(item: MediaItem? = null): List<StreamProvider> =
        if (item?.mediaType == "movie" && item.originalLanguage == "ja" &&
            PlaybackKind.forItem(item) == PlaybackKind.AnimatedMovie) withCineSrc else all

    fun ordered(item: MediaItem? = null, stats: (String) -> ProviderStat): List<StreamProvider> {
        val choices = allProviders(item)
        val samples = choices.associate { it.id to stats(it.id) }
        return choices.sortedWith(
            compareBy<StreamProvider> { samples.getValue(it.id).consecutiveBad }
                .thenBy { speedRank(samples.getValue(it.id)) }
                .thenBy {
                    val sample = samples.getValue(it.id)
                    sample.lastLatencyMs.takeIf { ms -> sample.ok > 0 && ms > 0 } ?: Long.MAX_VALUE
                }
        )
    }

    private fun speedRank(stat: ProviderStat): Int = when {
        stat.ok <= 0 || stat.lastLatencyMs <= 0 -> 1
        stat.lastLatencyMs <= 5_000 -> 0
        else -> 2
    }

    fun build(providerId: String, item: MediaItem, season: Int, episode: Int, resumeSeconds: Int): String =
        byId(providerId, item).build(item, season.coerceAtLeast(1), episode.coerceAtLeast(1), resumeSeconds)

    suspend fun probe(provider: StreamProvider, item: MediaItem, season: Int, episode: Int): ProbeResult =
        withContext(Dispatchers.IO) {
            val url = provider.build(item, season, episode, 0)
            val started = System.nanoTime()
            fun elapsed() = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)
            var conn: HttpURLConnection? = null
            try {
                conn = URL(url).openConnection() as HttpURLConnection
                conn.instanceFollowRedirects = true
                conn.connectTimeout = 7_000
                conn.readTimeout = 7_000
                conn.requestMethod = "GET"
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) CineFrame")
                val code = conn.responseCode
                ProbeResult(provider.id, code in 200..299, elapsed(), code)
            } catch (e: Exception) {
                ProbeResult(provider.id, false, elapsed(), null)
            } finally {
                conn?.disconnect()
            }
        }

    private inline fun buildUrl(base: String, block: StringBuilder.() -> Unit): String {
        val params = StringBuilder()
        params.block()
        return if (params.isEmpty()) base else "$base?$params"
    }

    private fun StringBuilder.append(key: String, value: String) {
        if (isNotEmpty()) append('&')
        append(key).append('=').append(URLEncoder.encode(value, "UTF-8"))
    }
}
