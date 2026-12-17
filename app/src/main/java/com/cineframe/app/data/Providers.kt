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
 * Audio track requested from a server. Embeds that accept an audio parameter
 * get it in the URL; the rest play whatever track they default to, so the
 * preference is a request rather than a guarantee.
 */
enum class AudioTrack(val key: String, val label: String, val shortLabel: String) {
    Original("original", "Original audio", "Original"),
    EnglishDub("dub", "English dub", "Dub");

    /**
     * True when the dub is actually a different recording. English-language
     * titles have nothing to switch to, so the player stays quiet about dubs.
     */
    fun isDistinctFor(item: MediaItem): Boolean =
        this == EnglishDub && item.originalLanguage != "en"

    companion object {
        fun fromKey(key: String?): AudioTrack = entries.firstOrNull { it.key == key } ?: Original
    }
}

/**
 * Subtitle language hint. [Auto] sends nothing and lets the embed player
 * decide, which is why it is the default: no parameter is better than a wrong
 * one on a server whose behaviour was never measured.
 */
enum class SubtitleTrack(val key: String, val label: String, val code: String) {
    Auto("auto", "Player default", ""),
    English("en", "English", "en"),
    Arabic("ar", "Arabic", "ar"),
    Spanish("es", "Spanish", "es"),
    French("fr", "French", "fr"),
    Hindi("hi", "Hindi", "hi"),
    Indonesian("id", "Indonesian", "id"),
    Portuguese("pt", "Portuguese", "pt"),
    Vietnamese("vi", "Vietnamese", "vi");

    companion object {
        fun fromKey(key: String?): SubtitleTrack = entries.firstOrNull { it.key == key } ?: Auto
    }
}

/**
 * The stream ladder. Every provider takes a TMDB id, so no scraping or
 * resolving happens on the device - the embed service owns playback. The
 * ladder exists because these domains come and go; when one stops answering
 * the player moves to the next.
 *
 * [audioBuild] and [subtitleBuild] are present only where the embed
 * understands that parameter; [supportsAudio] and [supportsSubtitles] derive
 * from them so capability can never drift from the URL that is actually built.
 */
data class StreamProvider(
    val id: String,
    val label: String,
    val supportsResume: Boolean = false,
    val appliesTo: (MediaItem) -> Boolean = { true },
    val audioBuild: ((item: MediaItem, season: Int, episode: Int, resume: Int, audio: AudioTrack) -> String)? = null,
    val subtitleBuild: ((item: MediaItem, season: Int, episode: Int, resume: Int, subtitle: SubtitleTrack) -> String)? = null,
    val build: (item: MediaItem, season: Int, episode: Int, resumeSeconds: Int) -> String,
) {
    val supportsAudio: Boolean get() = audioBuild != null
    val supportsSubtitles: Boolean get() = subtitleBuild != null

    /**
     * Route for one title. A non-default audio request wins over a subtitle
     * hint when an embed somehow accepts both; otherwise the request that the
     * provider supports is applied and everything else falls back to [build].
     */
    fun url(item: MediaItem, season: Int, episode: Int, resumeSeconds: Int,
        audio: AudioTrack, subtitle: SubtitleTrack): String {
        if (audio != AudioTrack.Original) audioBuild?.let { return it(item, season, episode, resumeSeconds, audio) }
        if (subtitle != SubtitleTrack.Auto) subtitleBuild?.let { return it(item, season, episode, resumeSeconds, subtitle) }
        return build(item, season, episode, resumeSeconds)
    }
}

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
     * All 35 routes: the 25 exercised by the December browser benchmark,
     * 1337Embed and AniKino from the 1.3 catalog, plus eight embeds verified
     * live in December 2026 (Braflix, VidSrc.party, MoviePire, BingeAPI,
     * VidCore, MultiEmbed, VidSrc.ru and VidSrc.me). Braflix, VidSrc.party and
     * MoviePire document an audio parameter, so they extend the dub ladder.
     * Ranked by confirmed playback; CineSrc passed all four categories, so it
     * is a general provider rather than an anime-film specialist.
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
        StreamProvider("vidsrcto", "VidSrc.to", subtitleBuild = { item, s, e, _, subtitle ->
            buildUrl("https://vidsrc.to/embed/${mediaPath(item, s, e)}") { append("ds_lang", subtitle.code) }
        }) { item, s, e, _ ->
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
        StreamProvider(
            id = "aniflow",
            label = "AniFlow",
            audioBuild = { item, s, e, _, audio ->
                val track = if (audio == AudioTrack.EnglishDub) "english" else originalAudio(item)
                "https://api.aniflow.cc/embed/${mediaPath(item, s, e)}/audio=%22$track%22"
            },
        ) { item, s, e, _ ->
            "https://api.aniflow.cc/embed/${mediaPath(item, s, e)}/audio=%22${originalAudio(item)}%22"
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
        StreamProvider("vidsrcsh", "VidSrc.sh", subtitleBuild = { item, s, e, _, subtitle ->
            buildUrl("https://vidsrc.sh/embed/${mediaPath(item, s, e)}") {
                append("autoplay", "1")
                append("ds_lang", subtitle.code)
            }
        }) { item, s, e, _ ->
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
        // Track-capable embeds found by searching live documentation. Both are
        // TMDB-keyed and take an explicit sub/dub parameter, so they are the
        // only real fallbacks when a dub is requested.
        StreamProvider(
            id = "1337embed",
            label = "1337Embed",
            supportsResume = true,
            audioBuild = { item, s, e, resume, audio ->
                buildUrl(seriesOrMovie(item, s, e, "https://1337embed.wtf")) {
                    append("audio", if (audio == AudioTrack.EnglishDub) "dub" else "sub")
                    if (resume > 15) append("t", "$resume")
                }
            },
        ) { item, s, e, resume ->
            buildUrl(seriesOrMovie(item, s, e, "https://1337embed.wtf")) {
                if (resume > 15) append("t", "$resume")
            }
        },
        StreamProvider(
            id = "anikino",
            label = "AniKino",
            // The anime catalogue is TMDB's TV namespace, so films are excluded.
            appliesTo = { it.isTv },
            audioBuild = { item, s, e, _, audio ->
                "https://anikino.net/embed/anime/${item.id}/$e?season=$s&audio=${if (audio == AudioTrack.EnglishDub) "dub" else "sub"}"
            },
        ) { item, s, e, _ ->
            "https://anikino.net/embed/anime/${item.id}/$e?season=$s"
        },
        // Current embeds verified in December 2026. Braflix, VidSrc.party and
        // MoviePire share a player engine that documents ?audio=dub.
        dubAudio("braflix", "Braflix", "https://braflix.dev"),
        dubAudio("vidsrcparty", "VidSrc.party", "https://vidsrc.party"),
        dubAudio("moviepire", "MoviePire", "https://video.moviepire.co"),
        StreamProvider("bingeapi", "BingeAPI") { item, s, e, _ ->
            "https://bingeapi.st/embed/${mediaPath(item, s, e)}"
        },
        StreamProvider("vidcore", "VidCore") { item, s, e, _ ->
            "https://vidcore.org/embed/${mediaPath(item, s, e)}"
        },
        StreamProvider("multiembed", "MultiEmbed") { item, s, e, _ ->
            buildUrl("https://multiembed.mov/") {
                append("video_id", "${item.id}")
                append("tmdb", "1")
                if (item.isTv) {
                    append("s", "$s")
                    append("e", "$e")
                }
            }
        },
        StreamProvider("vidsrcru", "VidSrc.ru") { item, s, e, _ ->
            "https://vidsrc.ru/embed/${mediaPath(item, s, e)}"
        },
        StreamProvider("vidsrcme", "VidSrc.me") { item, s, e, _ ->
            buildUrl("https://vidsrc.me/embed/${if (item.isTv) "tv" else "movie"}") {
                append("tmdb", "${item.id}")
                if (item.isTv) {
                    append("season", "$s")
                    append("episode", "$e")
                }
            }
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

    /** Embeds that accept an audio-track parameter; only these can honour a dub request. */
    val audioProviders: List<StreamProvider> get() = catalog.filter { it.supportsAudio }

    /** Embeds that accept a subtitle language hint. */
    val subtitleProviders: List<StreamProvider> get() = catalog.filter { it.supportsSubtitles }

    fun ordered(stats: (String) -> ProviderStat, audio: AudioTrack = AudioTrack.Original): List<StreamProvider> {
        // Strict track mode: a dub request may only use servers that can change
        // the audio track. Offering the others would silently play the wrong one.
        val pool = if (audio != AudioTrack.Original) catalog.filter { it.supportsAudio } else catalog
        val samples = catalog.associate { it.id to stats(it.id) }
        return pool.sortedWith(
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

    fun build(providerId: String, item: MediaItem, season: Int, episode: Int, resumeSeconds: Int,
        audio: AudioTrack = AudioTrack.Original, subtitle: SubtitleTrack = SubtitleTrack.Auto): String =
        byId(providerId).url(item, season.coerceAtLeast(1), episode.coerceAtLeast(1), resumeSeconds, audio, subtitle)

    suspend fun probe(provider: StreamProvider, item: MediaItem, season: Int, episode: Int,
        audio: AudioTrack = AudioTrack.Original): ProbeResult =
        withContext(Dispatchers.IO) {
            val url = provider.url(item, season, episode, 0, audio, SubtitleTrack.Auto)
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

    /**
     * AniFlow accepts `japanese` or `english` only. Anime without a TMDB
     * language still defaults to Japanese, which is what its original track is.
     */
    private fun originalAudio(item: MediaItem): String = when {
        item.originalLanguage == "ja" -> "japanese"
        item.originalLanguage == null && 16 in item.genreIds -> "japanese"
        else -> "english"
    }

    private fun mediaPath(item: MediaItem, season: Int, episode: Int): String =
        if (item.isTv) "tv/${item.id}/$season/$episode" else "movie/${item.id}"

    /** A movie/TV embed whose documented audio parameter is `audio=dub`. */
    private fun dubAudio(id: String, label: String, base: String): StreamProvider = StreamProvider(
        id = id,
        label = label,
        audioBuild = { item, s, e, _, audio ->
            buildUrl("$base/embed/${mediaPath(item, s, e)}") {
                if (audio == AudioTrack.EnglishDub) append("audio", "dub")
            }
        },
    ) { item, s, e, _ -> "$base/embed/${mediaPath(item, s, e)}" }

    private fun mediaSlug(item: MediaItem, season: Int, episode: Int): String =
        if (item.isTv) "${item.id}-$season-$episode" else "${item.id}"

    private fun seriesOrMovie(item: MediaItem, season: Int, episode: Int, base: String): String =
        if (item.isTv) "$base/embed/series/${item.id}/$season/$episode" else "$base/embed/movie/${item.id}"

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
