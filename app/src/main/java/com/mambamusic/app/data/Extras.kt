package com.mambamusic.app.data

import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.ConcurrentHashMap

/** Volumen parejo (como YouTube) y saltar partes sin música (SponsorBlock). */
object Extras {

    private val loudness = ConcurrentHashMap<String, Double>()
    private val segments = ConcurrentHashMap<String, List<Pair<Long, Long>>>()

    /**
     * Cuánto más alto suena la canción que lo normal, en dB (YouTube lo mide).
     * Devuelve null si no se pudo saber.
     */
    fun loudnessDb(videoId: String): Double? {
        loudness[videoId]?.let { return it }
        MusicRepo.knownLoudness(videoId)?.let { loudness[videoId] = it; return it }
        return try {
            val req = Request.Builder()
                .url("https://www.youtube.com/watch?v=$videoId&hl=en")
                .header("User-Agent", NpDownloader.USER_AGENT)
                .header("Cookie", "CONSENT=YES+1; SOCS=CAI")
                .build()
            MusicRepo.http.newCall(req).execute().use { resp ->
                val html = resp.body?.string() ?: return null
                val m = Regex("\"loudnessDb\":(-?[0-9.]+)").find(html) ?: return null
                val db = m.groupValues[1].toDoubleOrNull() ?: return null
                loudness[videoId] = db
                db
            }
        } catch (e: Exception) {
            null
        }
    }

    /** Volumen a usar: solo se bajan las canciones que suenan más alto, como hace YouTube. */
    fun volumeFor(db: Double?): Float {
        if (db == null || db <= 0) return 1f
        return Math.pow(10.0, -db / 20.0).toFloat().coerceIn(0.2f, 1f)
    }

    /** Partes sin música (intros habladas, skits) marcadas por la comunidad de SponsorBlock. En ms. */
    fun noMusicSegments(videoId: String): List<Pair<Long, Long>> {
        segments[videoId]?.let { return it }
        return try {
            val req = Request.Builder()
                .url("https://sponsor.ajay.app/api/skipSegments?videoID=$videoId&category=music_offtopic")
                .build()
            MusicRepo.http.newCall(req).execute().use { resp ->
                val list = if (resp.code == 200) {
                    val arr = JSONArray(resp.body?.string() ?: "[]")
                    (0 until arr.length()).mapNotNull { i ->
                        val seg = arr.getJSONObject(i).optJSONArray("segment") ?: return@mapNotNull null
                        val start = (seg.getDouble(0) * 1000).toLong()
                        val end = (seg.getDouble(1) * 1000).toLong()
                        if (end > start + 1000) start to end else null
                    }.sortedBy { it.first }
                } else emptyList()
                if (resp.code == 200 || resp.code == 404) segments[videoId] = list
                list
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
}
