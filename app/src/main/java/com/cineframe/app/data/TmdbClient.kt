package com.cineframe.app.data

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Explicit refresh ignores cached reads for this collection of requests only. */
internal class FreshCatalog : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<FreshCatalog>
}

class TmdbException(message: String, val httpCode: Int? = null) : Exception(message)

/**
 * Thin TMDB client on top of HttpURLConnection: no Retrofit, no reflection,
 * no hidden network stack. Responses are cached in memory for a few minutes so
 * going back and forth between screens stays instant.
 */
class TmdbClient(private val settings: SettingsStore) {

    private data class CacheEntry(val at: Long, val body: JSONObject)

    private val cache = object : LinkedHashMap<String, CacheEntry>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CacheEntry>?) = size > 80
    }

    suspend fun get(path: String, params: Map<String, String> = emptyMap()): JSONObject =
        withContext(Dispatchers.IO) {
            val key = settings.apiBaseUrl + "|" + settings.apiKey + "|" + path + params.toSortedMap()
            if (coroutineContext[FreshCatalog] == null) synchronized(cache) {
                cache[key]?.let { if (android.os.SystemClock.elapsedRealtime() - it.at < CACHE_MS) return@withContext it.body }
            }
            val url = buildUrl(path, params)
            val body = request(url)
            synchronized(cache) { cache[key] = CacheEntry(android.os.SystemClock.elapsedRealtime(), body) }
            body
        }

    private fun buildUrl(path: String, params: Map<String, String>): String {
        val base = settings.apiBaseUrl.ifBlank { TMDB_BASE }
        val query = params.filterValues { it.isNotBlank() }
            .map { (k, v) -> "$k=${enc(v)}" }
            .toMutableList()
        if (settings.usesProxy) {
            query.add(0, "path=${enc(path)}")
            return "$base/tmdb-proxy?" + query.joinToString("&")
        }
        val apiKey = settings.apiKey
        if (apiKey.isNotBlank()) query.add("api_key=${enc(apiKey)}")
        val q = if (query.isEmpty()) "" else "?" + query.joinToString("&")
        return "$base/$path$q"
    }

    private fun request(url: String): JSONObject {
        val conn = URL(url).openConnection() as HttpURLConnection
        return try {
            conn.connectTimeout = 12_000
            conn.readTimeout = 20_000
            conn.requestMethod = "GET"
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("User-Agent", "CineFrame-Android")
            val code = conn.responseCode
            if (code !in 200..299) {
                throw TmdbException(friendlyError(code), code)
            }
            conn.inputStream.bufferedReader().use { JSONObject(it.readText()) }
        } catch (e: TmdbException) {
            throw e
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            throw TmdbException("Couldn't reach TMDB. Check your connection and try again.")
        } finally {
            conn.disconnect()
        }
    }

    private fun friendlyError(code: Int): String = when (code) {
        401 -> "That TMDB API key was rejected. Double-check it in Settings."
        404 -> "That title isn't available on TMDB."
        429 -> "TMDB is rate-limiting requests. Give it a minute."
        else -> "TMDB request failed ($code)."
    }

    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8")

    private companion object {
        const val TMDB_BASE = "https://api.themoviedb.org/3"
        const val CACHE_MS = 3 * 60 * 1000L
    }
}
