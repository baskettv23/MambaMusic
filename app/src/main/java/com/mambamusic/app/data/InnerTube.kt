package com.mambamusic.app.data

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/**
 * Conexión directa con la API interna de YouTube Music (InnerTube),
 * igual que hace VIVI Music: el audio sale del cliente ANDROID_VR
 * (direcciones directas, sin descifrar, carga rápida y trae el volumen medido).
 */
object InnerTube {

    private const val BASE = "https://music.youtube.com/youtubei/v1/"
    private val JSON = "application/json".toMediaType()

    private object VR {
        const val NAME = "ANDROID_VR"
        const val ID = "28"
        const val VERSION = "1.43.32"
        const val UA = "com.google.android.apps.youtube.vr.oculus/1.43.32 (Linux; U; Android 12; en_US; " +
            "Quest 3; Build/SQ3A.220605.009.A1; Cronet/107.0.5284.2)"
    }

    private object Remix {
        const val NAME = "WEB_REMIX"
        const val ID = "67"
        const val VERSION = "1.20261115.14.00"
        const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"
    }

    /** Orden de preferencia de formatos de audio (iguales en todos los clientes). */
    val AUDIO_ITAGS = listOf(251, 140, 250, 249, 139)

    @Volatile private var visitorData: String? = null

    /** Identificador de visitante que pide YouTube (como un "invitado"). */
    private fun visitor(): String? {
        visitorData?.let { return it }
        return try {
            val req = Request.Builder().url("https://music.youtube.com/sw.js_data")
                .header("User-Agent", Remix.UA).build()
            MusicRepo.http.newCall(req).execute().use { resp ->
                val text = resp.body?.string() ?: return null
                val arr = JSONArray(text.substring(text.indexOf('[')))
                val inner = arr.getJSONArray(0).getJSONArray(2)
                for (i in 0 until inner.length()) {
                    val v = inner.opt(i)
                    if (v is String && v.matches(Regex("^Cg[ts].*"))) {
                        visitorData = v
                        return v
                    }
                }
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun context(name: String, version: String, android: Boolean): JSONObject {
        val client = JSONObject()
            .put("clientName", name)
            .put("clientVersion", version)
            .put("hl", if (Settings.now.lang == "en") "en" else "es")
            .put("gl", "US")
        if (android) {
            client.put("osName", "Android").put("osVersion", "12")
                .put("deviceMake", "Oculus").put("deviceModel", "Quest 3")
                .put("androidSdkVersion", "32")
        }
        visitor()?.let { client.put("visitorData", it) }
        return JSONObject().put("client", client)
    }

    private fun post(endpoint: String, body: JSONObject, clientId: String, version: String, ua: String): JSONObject {
        val builder = Request.Builder()
            .url("$BASE$endpoint?prettyPrint=false")
            .post(body.toString().toRequestBody(JSON))
            .header("User-Agent", ua)
            .header("X-Goog-Api-Format-Version", "1")
            .header("X-YouTube-Client-Name", clientId)
            .header("X-YouTube-Client-Version", version)
            .header("X-Origin", "https://music.youtube.com")
            .header("Referer", "https://music.youtube.com/")
        visitorData?.let { builder.header("X-Goog-Visitor-Id", it) }
        MusicRepo.http.newCall(builder.build()).execute().use { resp ->
            val text = resp.body?.string() ?: ""
            if (!resp.isSuccessful) throw IllegalStateException("InnerTube $endpoint: HTTP ${resp.code}")
            return JSONObject(text)
        }
    }

    data class VrStream(val url: String, val contentLength: Long, val loudnessDb: Double?, val userAgent: String)

    /** Pide el audio con el cliente ANDROID_VR. Devuelve null si YouTube no lo deja. */
    fun playerVr(videoId: String): VrStream? {
        val body = JSONObject()
            .put("context", context(VR.NAME, VR.VERSION, android = true))
            .put("videoId", videoId)
            .put("contentCheckOk", true)
            .put("racyCheckOk", true)
        val res = post("player", body, VR.ID, VR.VERSION, VR.UA)
        val status = res.optJSONObject("playabilityStatus")?.optString("status")
        if (status != "OK") return null
        val formats = res.optJSONObject("streamingData")?.optJSONArray("adaptiveFormats") ?: return null
        val audio = (0 until formats.length()).map { formats.getJSONObject(it) }
            .filter { it.optString("mimeType").startsWith("audio/") && it.has("url") }
        val best = AUDIO_ITAGS.firstNotNullOfOrNull { itag -> audio.firstOrNull { it.optInt("itag") == itag } }
            ?: audio.maxByOrNull { it.optInt("bitrate") }
            ?: return null
        val loud = res.optJSONObject("playerConfig")?.optJSONObject("audioConfig")?.let {
            if (it.has("loudnessDb")) it.optDouble("loudnessDb") else null
        } ?: best.optDouble("loudnessDb").takeIf { !it.isNaN() }
        return VrStream(
            url = best.getString("url"),
            contentLength = best.optString("contentLength").toLongOrNull() ?: -1L,
            loudnessDb = loud,
            userAgent = VR.UA,
        )
    }

    /** Radio de una canción: canciones parecidas para seguir sonando cuando se acaba la cola. */
    fun radio(videoId: String): List<Song> {
        val body = JSONObject()
            .put("context", context(Remix.NAME, Remix.VERSION, android = false))
            .put("videoId", videoId)
            .put("playlistId", "RDAMVM$videoId")
            .put("isAudioOnly", true)
        val res = post("next", body, Remix.ID, Remix.VERSION, Remix.UA)
        val panel = res.optJSONObject("contents")
            ?.optJSONObject("singleColumnMusicWatchNextResultsRenderer")
            ?.optJSONObject("tabbedRenderer")
            ?.optJSONObject("watchNextTabbedResultsRenderer")
            ?.optJSONArray("tabs")?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")?.optJSONObject("content")
            ?.optJSONObject("musicQueueRenderer")?.optJSONObject("content")
            ?.optJSONObject("playlistPanelRenderer")
            ?.optJSONArray("contents") ?: return emptyList()
        val out = mutableListOf<Song>()
        for (i in 0 until panel.length()) {
            val r = panel.optJSONObject(i)?.optJSONObject("playlistPanelVideoRenderer") ?: continue
            val id = r.optString("videoId")
            if (id.isBlank()) continue
            val title = runs(r.optJSONObject("title"))
            val artist = r.optJSONObject("shortBylineText")?.let { runs(it) }?.ifBlank { null }
                ?: r.optJSONObject("longBylineText")?.optJSONArray("runs")?.optJSONObject(0)?.optString("text") ?: ""
            val thumbs = r.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
            val thumb = thumbs?.optJSONObject(thumbs.length() - 1)?.optString("url")
                ?.replace(Regex("=w\\d+-h\\d+"), "=w544-h544") ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"
            val dur = parseDuration(runs(r.optJSONObject("lengthText")))
            out += Song(id, title, artist, thumb, dur)
        }
        return out
    }

    /** Sugerencias mientras escribes en Buscar. */
    fun suggestions(input: String): List<String> {
        if (input.isBlank()) return emptyList()
        val body = JSONObject()
            .put("context", context(Remix.NAME, Remix.VERSION, android = false))
            .put("input", input)
        val res = post("music/get_search_suggestions", body, Remix.ID, Remix.VERSION, Remix.UA)
        val sections = res.optJSONArray("contents") ?: return emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until sections.length()) {
            val items = sections.optJSONObject(i)?.optJSONObject("searchSuggestionsSectionRenderer")
                ?.optJSONArray("contents") ?: continue
            for (j in 0 until items.length()) {
                val s = items.optJSONObject(j)?.optJSONObject("searchSuggestionRenderer")?.optJSONObject("suggestion")
                    ?: continue
                val text = runs(s)
                if (text.isNotBlank()) out += text
            }
        }
        return out.distinct().take(8)
    }

    private fun runs(o: JSONObject?): String {
        val arr = o?.optJSONArray("runs") ?: return o?.optString("simpleText") ?: ""
        return (0 until arr.length()).joinToString("") { arr.optJSONObject(it)?.optString("text") ?: "" }
    }

    private fun parseDuration(text: String): Long {
        val parts = text.split(":").mapNotNull { it.trim().toLongOrNull() }
        if (parts.isEmpty()) return 0
        return parts.fold(0L) { acc, n -> acc * 60 + n }
    }
}
