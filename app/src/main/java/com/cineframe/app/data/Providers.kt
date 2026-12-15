package com.cineframe.app.data

import androidx.compose.runtime.Immutable
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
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

    private val cineSrc = StreamProvider("cinesrc", "CineSrc", supportsResume = true) { item, s, e, resume ->
        if (item.isTv) buildUrl("https://cinesrc.st/embed/tv/${item.id}") {
            append("s", "$s")
            append("e", "$e")
            append("autonext", "false")
        } else buildUrl("https://cinesrc.st/embed/movie/${item.id}") {
            if (resume > 15) {
                append("t", "$resume")
                append("continueprompt", "false")
            }
        }
    }

    /**
     * The 25 routes exercised by the December browser benchmark, ranked by
     * confirmed playback. CineSrc passed all four categories, so it is now a
     * general provider rather than an anime-film specialist.
     */
    val catalog: List<StreamProvider> = listOf(
        cineSrc,
        StreamProvider("shuttletv", "ShuttleTV") { item, s, e, _ ->
            if (item.isTv) "https://shuttletv.pk/watch/${item.id}?s=$s&e=$e"
            else "https://shuttletv.pk/watch/${item.id}"
        },
        StreamProvider("vidora", "Vidora") { item, s, e, _ ->
            "https://vidora.ac/${mediaPath(item, s, e)}?autoplay=true"
        },
        StreamProvider("vidzee", "VidZee") { item, s, e, _ ->
            "https://player.vidzee.wtf/embed/${mediaPath(item, s, e)}"
        },
        StreamProvider("vixsrc", "VixSrc") { item, s, e, _ ->
            "https://vixsrc.to/${mediaPath(item, s, e)}"
        },
        StreamProvider("vidlink", "VidLink", supportsResume = true) { item, s, e, resume ->
            buildUrl("https://vidlink.pro/${mediaPath(item, s, e)}") {
                if (resume > 15) append("startAt", "$resume")
                append("autoplay", "true")
            }
        },
        StreamProvider("vidnest", "VidNest", supportsResume = true) { item, s, e, resume ->
            buildUrl("https://vidnest.fun/${mediaPath(item, s, e)}") {
                if (resume > 15) append("startAt", "$resume")
            }
        },
        StreamProvider("vidsrcto", "VidSrc.to") { item, s, e, _ ->
            "https://vidsrc.to/embed/${mediaPath(item, s, e)}"
        },
        StreamProvider("vidsrcsu", "VidSrc.su") { item, s, e, _ ->
            "https://vidsrc.su/embed/${mediaPath(item, s, e)}"
        },
        StreamProvider("embedheaven", "EmbedHeaven") { item, s, e, _ ->
            buildUrl("https://player.embedheaven.st/${mediaPath(item, s, e)}") {
                append("autoplay", "1")
                append("showServersTab", "0")
            }
        },
        StreamProvider("2embedcc", "2Embed.cc") { item, s, e, _ ->
            if (item.isTv) "https://www.2embed.cc/embedtv/${item.id}&s=$s&e=$e"
            else "https://www.2embed.cc/embed/${item.id}"
        },
        StreamProvider("vidrift", "VidRift") { item, s, e, _ ->
            "https://embed.vidrift.net/embed/${mediaPath(item, s, e)}"
        },
        StreamProvider("autoembed", "AutoEmbed") { item, s, e, _ ->
            val kind = if (item.isTv) "tv" else "movie"
            "https://autoembed.me/$kind/tmdb/${mediaSlug(item, s, e)}?autoplay=1"
        },
        StreamProvider("nontongo", "Nontongo") { item, s, e, _ ->
            "https://www.nontongo.win/embed/${mediaPath(item, s, e)}"
        },
        StreamProvider("aniflow", "AniFlow") { item, s, e, _ ->
            val audio = if (16 in item.genreIds) "audio=%22japanese%22" else "audio=%22english%22"
            "https://api.aniflow.cc/embed/${mediaPath(item, s, e)}/$audio"
        },
        StreamProvider("vidlux", "VidLux") { item, s, e, _ ->
            "https://vidlux.xyz/embed/${mediaPath(item, s, e)}?autoplay=true"
        },
        StreamProvider("embedwave", "EmbedWave") { item, s, e, _ ->
            "https://embedwave.cc/embed/${mediaPath(item, s, e)}"
        },
        StreamProvider("primesrc", "PrimeSrc") { item, s, e, _ ->
            buildUrl("https://primesrc.me/embed/${if (item.isTv) "tv" else "movie"}") {
                append("tmdb", "${item.id}")
                if (item.isTv) {
                    append("season", "$s")
                    append("episode", "$e")
                }
            }
        },
        StreamProvider("vsembed", "VSEmbed") { item, s, e, _ ->
            "https://vsembed.ru/embed/${mediaPath(item, s, e)}"
        },
        StreamProvider("videasy-ws", "Videasy") { item, s, e, _ ->
            "https://player.videasy.ws/embed/${mediaPath(item, s, e)}"
        },
        StreamProvider("vidsrcsh", "VidSrc.sh") { item, s, e, _ ->
            "https://vidsrc.sh/embed/${mediaPath(item, s, e)}?autoplay=1"
        },
        StreamProvider("stellar", "Stellar") { item, s, e, _ ->
            val kind = if (item.isTv) "tv" else "movie"
            "https://stellar.rip/en/watch/embed/$kind/${mediaSlug(item, s, e)}"
        },
        StreamProvider("vidy", "Vidy") { item, s, e, _ ->
            "https://vidy.st/${mediaPath(item, s, e)}?autoplay=true"
        },
        StreamProvider("streamimdb", "StreamIMDb") { item, s, e, _ ->
            "https://streamimdb.ru/embed/${mediaPath(item, s, e)}"
        },
        StreamProvider("flixer", "Flixer") { item, s, e, _ ->
            "https://flixer.gd/watch/${mediaPath(item, s, e)}"
        },
    )

    /** The six entries shown first in the player sheet, best first. */
    val bestSix: List<String> = catalog.take(6).map { it.id }

    val defaultOrder: List<String> = catalog.map { it.id }

    fun byId(id: String): StreamProvider =
        catalog.firstOrNull { it.id == id } ?: catalog.first()

    fun featured(): List<StreamProvider> {
        val choices = catalog.associateBy { it.id }
        return bestSix.mapNotNull { choices[it] }
    }

    fun more(): List<StreamProvider> = catalog.filterNot { it.id in bestSix }

    fun ordered(stats: (String) -> ProviderStat): List<StreamProvider> {
        val samples = catalog.associate { it.id to stats(it.id) }
        return catalog.sortedWith(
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
        byId(providerId).build(item, season.coerceAtLeast(1), episode.coerceAtLeast(1), resumeSeconds)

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

    private fun mediaPath(item: MediaItem, season: Int, episode: Int): String =
        if (item.isTv) "tv/${item.id}/$season/$episode" else "movie/${item.id}"

    private fun mediaSlug(item: MediaItem, season: Int, episode: Int): String =
        if (item.isTv) "${item.id}-$season-$episode" else "${item.id}"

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
