package com.mambamusic.app.data

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/** Una línea de la letra; timeMs = -1 si la letra no viene sincronizada. */
data class LyricLine(val timeMs: Long, val text: String)

/** Letras sincronizadas de LRCLIB (la misma fuente que usa VIVI Music). */
object Lyrics {
    private val cache = ConcurrentHashMap<String, List<LyricLine>>()

    fun get(song: Song): List<LyricLine> {
        cache[song.id]?.let { return it }
        val title = cleanTitle(song.title)
        val artist = song.artist.substringBefore(",").substringBefore(" & ").trim()

        var best: JSONObject? = null
        runCatching {
            val url = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
                .addQueryParameter("track_name", title)
                .addQueryParameter("artist_name", artist)
                .apply { if (song.durationSec > 0) addQueryParameter("duration", song.durationSec.toString()) }
                .build()
            fetch(url.toString())?.let { best = JSONObject(it) }
        }
        if (best == null || (best?.optString("syncedLyrics").isNullOrBlank() && best?.optString("plainLyrics").isNullOrBlank())) {
            runCatching {
                val url = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
                    .addQueryParameter("q", "$title $artist").build()
                val arr = JSONArray(fetch(url.toString()) ?: "[]")
                val items = (0 until arr.length()).map { arr.getJSONObject(it) }
                best = items.minByOrNull { o ->
                    val synced = if (o.optString("syncedLyrics").isNotBlank() && o.optString("syncedLyrics") != "null") 0 else 1000
                    val d = if (song.durationSec > 0) kotlin.math.abs(o.optDouble("duration", 0.0) - song.durationSec).toInt() else 0
                    synced + d
                }
            }
        }
        val o = best ?: return emptyList()
        val synced = o.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
        val plain = o.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
        val lines = when {
            synced != null -> parseLrc(synced)
            plain != null -> plain.lines().map { LyricLine(-1, it) }
            else -> emptyList()
        }
        cache[song.id] = lines
        return lines
    }

    private fun fetch(url: String): String? {
        val req = Request.Builder().url(url).header("User-Agent", "MambaMusic (github.com/baskettv23/MambaMusic)").build()
        MusicRepo.http.newCall(req).execute().use { r ->
            return if (r.isSuccessful) r.body?.string() else null
        }
    }

    private val TIME = Regex("\\[(\\d+):(\\d+)(?:[.:](\\d+))?]")

    fun parseLrc(text: String): List<LyricLine> {
        val out = mutableListOf<LyricLine>()
        text.lines().forEach { line ->
            val times = TIME.findAll(line).toList()
            if (times.isEmpty()) return@forEach
            val words = line.replace(TIME, "").trim()
            times.forEach { m ->
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val frac = m.groupValues[3]
                val ms = when (frac.length) {
                    0 -> 0L
                    1 -> frac.toLong() * 100
                    2 -> frac.toLong() * 10
                    else -> frac.take(3).toLong()
                }
                out += LyricLine(min * 60_000 + sec * 1000 + ms, words)
            }
        }
        return out.sortedBy { it.timeMs }
    }

    private fun cleanTitle(t: String) = t
        .replace(Regex("\\s*[(\\[](official|video|audio|lyric|letra|visualizer|oficial|music video)[^)\\]]*[)\\]]", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s*-\\s*(official|video oficial).*$", RegexOption.IGNORE_CASE), "")
        .trim()
}
