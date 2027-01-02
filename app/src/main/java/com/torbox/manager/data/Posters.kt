package com.torbox.manager.data

import android.content.Context
import com.torbox.manager.data.api.DownloadItem
import com.torbox.manager.util.displayTitle
import com.torbox.manager.util.extractYear
import com.torbox.manager.util.isTvShow
import java.io.File
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/**
 * Real posters from Cinemeta (the Stremio catalog addon), looked up lazily
 * per visible card:
 *   GET https://v3-cinemeta.strem.io/catalog/movie/top/search=<title>.json
 *   GET https://v3-cinemeta.strem.io/catalog/series/top/search=<title>.json
 *   -> {"metas":[{"name":"Inception","releaseInfo":"2010",
 *                  "poster":"https://images.metahub.space/poster/small/tt1375666/img"}]}
 *
 * Matching is deliberately strict: a wrong poster is worse than the
 * generated cover, and many library titles (adult / personal files) will
 * never match — those get a cached negative result and keep the generated
 * cover forever, with no refetch.
 *
 * Cache: in-memory map mirrored to a small JSON file in filesDir
 * (poster_cache.json). Empty string = "looked up, no good match".
 * Network failures are NOT cached, so an offline first launch retries
 * later instead of pinning every card to the generated cover.
 */
object Posters {

    private data class Meta(val name: String, val releaseInfo: String?, val poster: String)

    /** key -> poster URL, or "" for a cached miss. */
    private val memory = ConcurrentHashMap<String, String>()
    private val diskLock = Any()
    @Volatile private var diskLoaded = false

    /** At most 4 Cinemeta lookups in flight, however many cards compose. */
    private val gate = Semaphore(4)

    private val http = OkHttpClient.Builder()
        .connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    /** Synchronous peek for first composition; null = unknown or known miss. */
    fun peek(item: DownloadItem): String? {
        val query = searchTitle(item)
        if (query.count { it.isLetter() } < 2) return null
        return memory[cacheKey(item, query)]?.ifEmpty { null }
    }

    /**
     * Poster URL for [item], or null when there is no confident match.
     * Never throws (except coroutine cancellation).
     */
    suspend fun posterFor(context: Context, item: DownloadItem): String? {
        val query = searchTitle(item)
        if (query.count { it.isLetter() } < 2) return null
        val key = cacheKey(item, query)
        memory[key]?.let { return it.ifEmpty { null } }
        return withContext(Dispatchers.IO) {
            loadDisk(context)
            memory[key]?.let { return@withContext it.ifEmpty { null } }
            gate.withPermit {
                // Another card with the same title may have resolved it
                // while this one waited for a permit.
                memory[key]?.let { return@withPermit it.ifEmpty { null } }
                try {
                    resolve(context, item, query, key)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
            }
        }
    }

    private fun resolve(context: Context, item: DownloadItem, query: String, key: String): String? {
        val tv = isTv(item)
        val year = extractYear(item.name)
            ?: item.mainVideoFile?.displayName?.let { extractYear(it) }
        val primary = if (tv) "series" else "movie"
        val secondary = if (tv) "movie" else "series"

        val firstMetas = fetch(primary, query)
        val firstBest = firstMetas?.let { bestMatch(it, query, year, tv) }
        if (firstBest != null && firstBest.second >= STRONG_SCORE) {
            return remember(context, key, upgrade(firstBest.first.poster))
        }

        val secondMetas = fetch(secondary, query)
        val secondBest = secondMetas?.let { bestMatch(it, query, year, !tv) }
        val best = listOfNotNull(firstBest, secondBest).maxByOrNull { it.second }
        if (best != null && best.second >= ACCEPT_SCORE) {
            return remember(context, key, upgrade(best.first.poster))
        }

        // Cache the miss only when both endpoints actually answered; if
        // either failed (offline, timeout) leave it uncached for a retry.
        if (firstMetas != null && secondMetas != null) {
            remember(context, key, "")
        }
        return null
    }

    private fun remember(context: Context, key: String, value: String): String? {
        memory[key] = value
        saveDisk(context)
        return value.ifEmpty { null }
    }

    /** Cinemeta "small" posters are tiny; "medium" is the card size. */
    private fun upgrade(url: String): String = url.replace("/small/", "/medium/")

    /** Metas for one catalog type, or null when the request itself failed. */
    private fun fetch(type: String, query: String): List<Meta>? {
        val encoded = URLEncoder.encode(query, "UTF-8").replace("+", "%20")
        val request = Request.Builder()
            .url("https://v3-cinemeta.strem.io/catalog/$type/top/search=$encoded.json")
            .header("User-Agent", "TorboxManager/1.9")
            .build()
        return runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val metas = JSONObject(body).optJSONArray("metas") ?: return emptyList()
                buildList {
                    for (i in 0 until metas.length()) {
                        val meta = metas.optJSONObject(i) ?: continue
                        val name = meta.optString("name").takeIf { it.isNotBlank() } ?: continue
                        val poster = meta.optString("poster")
                            .takeIf { it.startsWith("http") } ?: continue
                        add(
                            Meta(
                                name = name,
                                releaseInfo = meta.optString("releaseInfo")
                                    .takeIf { it.isNotBlank() },
                                poster = poster
                            )
                        )
                    }
                }
            }
        }.getOrNull()
    }

    // ---- Matching -------------------------------------------------------

    private const val STRONG_SCORE = 85
    private const val ACCEPT_SCORE = 65

    private fun bestMatch(
        metas: List<Meta>,
        query: String,
        year: String?,
        tv: Boolean
    ): Pair<Meta, Int>? =
        metas.map { it to score(it, query, year, tv) }
            .filter { it.second >= ACCEPT_SCORE }
            .maxByOrNull { it.second }

    /**
     * 100 exact normalized title; ~82 title is a word-boundary prefix of the
     * other (subtitle / part differences, few extra words); ~68-78 high
     * token containment. Everything weaker scores below [ACCEPT_SCORE] and
     * is rejected. A matching release year adds 12; a conflicting year
     * subtracts 30 (remakes), except series where a later season year is
     * expected and not penalized.
     */
    private fun score(meta: Meta, query: String, year: String?, tv: Boolean): Int {
        val q = normalize(query)
        val m = normalize(meta.name)
        if (q.isEmpty() || m.isEmpty()) return 0
        val qTokens = q.split(' ').toSet()
        val mTokens = m.split(' ').toSet()
        val metaYears = meta.releaseInfo?.let { info ->
            Regex("""\b(19|20)\d{2}\b""").findAll(info).map { it.value.toInt() }.toList()
        }.orEmpty()
        val itemYear = year?.toIntOrNull()
        val yearMatches = itemYear != null && metaYears.isNotEmpty() &&
            (itemYear in metaYears ||
                (metaYears.size >= 2 && itemYear in (metaYears.minOrNull() ?: itemYear)..(metaYears.maxOrNull() ?: itemYear)))

        var score = when {
            q == m -> 100
            m.startsWith("$q ") || q.startsWith("$m ") -> {
                val extra = abs(qTokens.size - mTokens.size)
                when {
                    // "Love" -> "Love Island" is a guess, unless the year
                    // confirms it.
                    qTokens.size == 1 && !yearMatches -> 40
                    extra <= 2 -> 82
                    extra <= 4 -> 70
                    else -> 55
                }
            }
            else -> {
                val overlap = qTokens.intersect(mTokens).size
                val containment = overlap.toDouble() / minOf(qTokens.size, mTokens.size)
                val jaccard = overlap.toDouble() / qTokens.union(mTokens).size
                when {
                    overlap >= 2 && containment >= 0.99 -> 78
                    overlap >= 2 && containment >= 0.8 && jaccard >= 0.5 -> 68
                    overlap >= 3 && containment >= 0.66 -> 60
                    else -> (containment * 40).toInt()
                }
            }
        }
        if (itemYear != null && metaYears.isNotEmpty()) {
            score += when {
                yearMatches -> 12
                tv && itemYear >= (metaYears.minOrNull() ?: itemYear) -> 0
                else -> -30
            }
        }
        return score
    }

    private fun normalize(text: String): String {
        var t = text.lowercase(Locale.ROOT).replace("&", " and ")
        t = t.replace(Regex("""[^\p{L}\p{N} ]"""), " ")
        t = t.replace(Regex("""\s+"""), " ").trim()
        for (article in listOf("the ", "a ", "an ")) {
            if (t.startsWith(article)) {
                t = t.removePrefix(article)
                break
            }
        }
        return t
    }

    // ---- Title cleaning -------------------------------------------------

    private fun isTv(item: DownloadItem): Boolean =
        isTvShow(item.name) ||
            (item.mainVideoFile?.displayName?.let { isTvShow(it) } == true)

    private fun cacheKey(item: DownloadItem, query: String): String =
        (if (isTv(item)) "series:" else "movie:") + normalize(query)

    /**
     * Searchable title: display title with episode tags (and everything
     * after them), parentheticals, quality tokens and the year stripped.
     * The year is kept when it IS the title ("1917", "2012").
     */
    private fun searchTitle(item: DownloadItem): String {
        var title = displayTitle(item)
        title = title.replace(Regex("""(?i)\bS\d{1,2}E\d{1,3}\b.*$"""), "")
        title = title.replace(Regex("""(?i)\bseason[\s._-]?\d+\b.*$"""), "")
        title = title.replace(Regex("""(?i)\b\d{1,2}x\d{2}\b.*$"""), "")
        title = title.replace(Regex("""[\(\[][^)\]]*[\)\]]"""), " ")
        title = title.replace(
            Regex(
                """(?i)\b(2160p|1080p|720p|480p|4k|uhd|hdr10?\+?|bluray|blu-ray|""" +
                    """web-dl|webrip|hdtv|remux|x26[45]|h\.?26[45]|hevc|complete|pack)\b"""
            ),
            " "
        )
        title = title.replace('.', ' ').replace('_', ' ')
        val withoutYear = title.replace(Regex("""\b(19|20)\d{2}\b"""), " ")
        if (withoutYear.count { it.isLetter() } >= 2) title = withoutYear
        return title.replace(Regex("""\s+"""), " ").trim(' ', '-', '–', ':', ',')
    }

    // ---- Disk cache -----------------------------------------------------

    private fun cacheFile(context: Context): File =
        File(context.applicationContext.filesDir, "poster_cache.json")

    private fun loadDisk(context: Context) {
        if (diskLoaded) return
        synchronized(diskLock) {
            if (diskLoaded) return
            diskLoaded = true
            runCatching {
                val file = cacheFile(context)
                if (!file.exists()) return
                val json = JSONObject(file.readText())
                for (key in json.keys()) {
                    memory.putIfAbsent(key, json.optString(key))
                }
            }
        }
    }

    private fun saveDisk(context: Context) {
        synchronized(diskLock) {
            runCatching {
                val json = JSONObject()
                for ((key, value) in memory) json.put(key, value)
                cacheFile(context).writeText(json.toString())
            }
        }
    }
}
